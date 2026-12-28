package com.example.lab.service;

import com.example.lab.dao.DBUtil;
import com.example.lab.dao.UserDAO;
import com.example.lab.model.User;

import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 登录校验：
 *   - 用户名不存在与口令错误返回同一句提示，不泄露账号是否存在；
 *   - 连续失败达到 5 次锁定 10 分钟（FR-05），锁定期内即使口令正确也拒绝；
 *   - 口令正确后才提示账号已停用，避免通过"账号已停用"枚举账号；
 *   - 旧版无盐 SHA-256 摘要的账号在登录成功后自动升级为 PBKDF2 加盐摘要；
 *   - 失败计数、锁定与摘要升级在同一事务内完成，账号行用 SELECT ... FOR UPDATE 锁住。
 */
public class AuthService {

    /** 连续登录失败达到该次数后锁定（需求 FR-05）。 */
    public static final int MAX_FAILED_ATTEMPTS = 5;
    /** 锁定分钟数（需求 FR-05）。 */
    public static final int LOCK_MINUTES = 10;

    private final UserDAO userDAO = new UserDAO();

    public User login(String username, String rawPassword) throws BusinessException, SQLException {
        if (username == null || username.trim().isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            throw new BusinessException("用户名和密码都不能为空");
        }
        String uname = username.trim();
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                User user = userDAO.findByUsernameForUpdate(conn, uname);
                if (user == null) {
                    conn.rollback();
                    throw new BusinessException("用户名或密码错误");
                }
                Date now = new Date();
                if (user.getLockedUntil() != null && user.getLockedUntil().after(now)) {
                    conn.rollback();
                    throw new BusinessException("账号已锁定，请于 "
                            + new SimpleDateFormat("HH:mm").format(user.getLockedUntil()) + " 后重试");
                }
                if (!PasswordDigest.matches(rawPassword, user.getPasswordHash(), user.getPasswordSalt())) {
                    int failed = user.getFailedLoginCount() + 1;
                    if (failed >= MAX_FAILED_ATTEMPTS) {
                        Date until = new Date(now.getTime() + LOCK_MINUTES * 60L * 1000L);
                        userDAO.updateLoginState(conn, user.getId(), 0, until);
                        conn.commit();
                        throw new BusinessException("连续登录失败 " + MAX_FAILED_ATTEMPTS + " 次，账号已锁定 "
                                + LOCK_MINUTES + " 分钟");
                    }
                    userDAO.updateLoginState(conn, user.getId(), failed, null);
                    conn.commit();
                    throw new BusinessException("用户名或密码错误");
                }

                // 口令正确：清零失败计数；旧版无盐摘要顺手升级为加盐摘要（同一事务）
                if (PasswordDigest.needsUpgrade(user.getPasswordSalt())) {
                    String salt = PasswordDigest.newSalt();
                    userDAO.updatePasswordHash(conn, user.getId(),
                            PasswordDigest.pbkdf2Hex(rawPassword, salt), salt);
                } else if (user.getFailedLoginCount() > 0 || user.getLockedUntil() != null) {
                    userDAO.updateLoginState(conn, user.getId(), 0, null);
                }
                conn.commit();

                // 口令正确后才提示停用，避免通过"账号已停用"枚举出系统里有哪些账号
                if (!user.isEnabled()) {
                    throw new BusinessException("账号已停用，请联系管理员");
                }
                user.setPasswordHash(null);
                user.setPasswordSalt(null);
                return user;
            } catch (BusinessException e) {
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
}
