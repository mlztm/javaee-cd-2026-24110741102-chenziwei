package com.example.lab.service;

import com.example.lab.dao.DBUtil;
import com.example.lab.dao.OperationLogDAO;
import com.example.lab.dao.UserDAO;
import com.example.lab.model.OperationLog;
import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 用户管理（仅管理员）：
 *   - 新增账号：用户名唯一、学生必须填学号、初始口令至少 6 位，库里只存 PBKDF2 加盐摘要（盐与摘要分列）；
 *   - 停用 / 启用：不能停用自己，也不能把最后一个启用的管理员停掉（否则系统再无人可管理）；
 *   - 重置口令：管理员直接设定新口令，重新生成随机盐并只存摘要，同时解除该账号的登录锁定；
 *   - 系统不提供自助注册，账号一律由管理员创建（与需求 FR-04 一致）。
 */
public class UserService {

    private static final Pattern USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,30}$");

    private final UserDAO userDAO = new UserDAO();
    private final OperationLogDAO logDAO = new OperationLogDAO();

    /** 列表只返回页面需要的字段，口令摘要统一抹掉，避免误展示。 */
    public List<User> listUsers() throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            List<User> users = userDAO.findAll(conn);
            for (User u : users) {
                u.setPasswordHash(null);
                u.setPasswordSalt(null);
            }
            return users;
        }
    }

    public long createUser(User operator, String username, String displayName, String roleText,
                           String studentNo, String rawPassword) throws BusinessException, SQLException {
        requireAdmin(operator);
        String uname = trim(username);
        if (!USERNAME.matcher(uname).matches()) {
            throw new BusinessException("用户名须为 3~30 位字母、数字或下划线");
        }
        String name = trim(displayName);
        if (name.isEmpty() || name.length() > 30) {
            throw new BusinessException("姓名不能为空，且不超过 30 个字");
        }
        UserRole role;
        try {
            role = UserRole.valueOf(trim(roleText));
        } catch (RuntimeException e) {
            throw new BusinessException("角色只能是 ADMIN / TEACHER / STUDENT");
        }
        String no = trim(studentNo);
        if (role == UserRole.STUDENT) {
            if (no.isEmpty() || no.length() > 20) {
                throw new BusinessException("学生账号必须填写学号（不超过 20 位）");
            }
        } else {
            no = null;
        }
        validatePassword(rawPassword);

        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (userDAO.findByUsername(conn, uname) != null) {
                    throw new BusinessException("用户名 " + uname + " 已存在");
                }
                User u = new User();
                u.setUsername(uname);
                u.setDisplayName(name);
                u.setRole(role);
                u.setStudentNo(no);
                u.setEnabled(true);
                String salt = PasswordDigest.newSalt();
                u.setPasswordSalt(salt);
                u.setPasswordHash(PasswordDigest.pbkdf2Hex(rawPassword, salt));
                long id = userDAO.insert(conn, u);

                writeLog(conn, "新增用户", operator.getDisplayName(), id,
                        uname + "（" + name + " / " + role.getLabel() + "）");
                conn.commit();
                return id;
            } catch (BusinessException e) {
                conn.rollback();
                throw e;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public void changeEnabled(User operator, long userId, boolean enabled)
            throws BusinessException, SQLException {
        requireAdmin(operator);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                User target = userDAO.findById(conn, userId);
                if (target == null) {
                    throw new BusinessException("用户不存在");
                }
                if (!enabled) {
                    if (target.getId().equals(operator.getId())) {
                        throw new BusinessException("不能停用自己的账号");
                    }
                    if (target.getRole() == UserRole.ADMIN && target.isEnabled()
                            && userDAO.countEnabledAdmins(conn) <= 1) {
                        throw new BusinessException("至少保留一个启用状态的管理员账号");
                    }
                }
                if (target.isEnabled() == enabled) {
                    throw new BusinessException("账号 " + target.getUsername() + " 已是" + (enabled ? "启用" : "停用") + "状态");
                }
                userDAO.updateEnabled(conn, userId, enabled);

                writeLog(conn, enabled ? "启用用户" : "停用用户", operator.getDisplayName(), userId,
                        target.getUsername() + "（" + target.getDisplayName() + "）");
                conn.commit();
            } catch (BusinessException e) {
                conn.rollback();
                throw e;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public void resetPassword(User operator, long userId, String rawPassword)
            throws BusinessException, SQLException {
        requireAdmin(operator);
        validatePassword(rawPassword);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                User target = userDAO.findById(conn, userId);
                if (target == null) {
                    throw new BusinessException("用户不存在");
                }
                String salt = PasswordDigest.newSalt();
                userDAO.updatePasswordHash(conn, userId, PasswordDigest.pbkdf2Hex(rawPassword, salt), salt);

                writeLog(conn, "重置口令", operator.getDisplayName(), userId,
                        target.getUsername() + "（" + target.getDisplayName() + "）");
                conn.commit();
            } catch (BusinessException e) {
                conn.rollback();
                throw e;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private void requireAdmin(User user) throws BusinessException {
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new BusinessException("只有管理员可以管理用户");
        }
    }

    private void validatePassword(String rawPassword) throws BusinessException {
        if (rawPassword == null || rawPassword.length() < 6 || rawPassword.length() > 64) {
            throw new BusinessException("口令长度须为 6 ~ 64 位");
        }
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private void writeLog(Connection conn, String action, String operator, Long targetId, String detail)
            throws SQLException {
        OperationLog log = new OperationLog();
        log.setAction(action);
        log.setOperator(operator);
        log.setTargetType("USER");
        log.setTargetId(targetId);
        log.setDetail(detail.length() > 300 ? detail.substring(0, 300) : detail);
        logDAO.insert(conn, log);
    }
}
