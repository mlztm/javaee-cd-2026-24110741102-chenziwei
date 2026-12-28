package com.example.lab.dao;

import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Date;
import java.util.List;

public class UserDAO {

    private static final RowMapper<User> MAPPER = new RowMapper<User>() {
        @Override
        public User map(ResultSet rs) throws SQLException {
            User u = new User();
            u.setId(rs.getLong("id"));
            u.setUsername(rs.getString("username"));
            u.setPasswordHash(rs.getString("password_hash"));
            u.setDisplayName(rs.getString("display_name"));
            u.setRole(UserRole.valueOf(rs.getString("role")));
            u.setStudentNo(rs.getString("student_no"));
            u.setEnabled(rs.getInt("enabled") != 0);
            u.setPasswordSalt(rs.getString("password_salt"));
            u.setFailedLoginCount(rs.getInt("failed_login_count"));
            Timestamp lockedUntil = rs.getTimestamp("locked_until");
            u.setLockedUntil(lockedUntil == null ? null : new Date(lockedUntil.getTime()));
            return u;
        }
    };

    public User findByUsername(Connection conn, String username) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT * FROM tb_user WHERE username = ?", MAPPER, username);
    }

    /** 登录时使用：行锁住该账号，避免并发登录请求把失败次数或锁定状态互相覆盖。 */
    public User findByUsernameForUpdate(Connection conn, String username) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT * FROM tb_user WHERE username = ? FOR UPDATE", MAPPER, username);
    }

    /**
     * 事务内锁住用户行（SELECT ... FOR UPDATE）。
     * 提交申请前调用：同一申请人并发提交的申请在锁上串行化，使 FR-15 重叠校验不被并发绕过。
     */
    public Long lockById(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT id FROM tb_user WHERE id = ? FOR UPDATE",
                new RowMapper<Long>() {
                    @Override
                    public Long map(ResultSet rs) throws SQLException {
                        return rs.getLong(1);
                    }
                }, id);
    }

    public User findById(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT * FROM tb_user WHERE id = ?", MAPPER, id);
    }

    /** 用户管理列表：按 id 升序。口令摘要与盐由 Service 在返回前抹掉，不进入页面。 */
    public List<User> findAll(Connection conn) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_user ORDER BY id", MAPPER);
    }

    public long insert(Connection conn, User u) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_user (username, password_hash, password_salt, display_name, role, student_no, enabled) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                u.getUsername(), u.getPasswordHash(), u.getPasswordSalt(), u.getDisplayName(), u.getRole().name(),
                u.getStudentNo(), u.isEnabled() ? 1 : 0);
    }

    public int updateEnabled(Connection conn, Long id, boolean enabled) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_user SET enabled = ? WHERE id = ?", enabled ? 1 : 0, id);
    }

    /**
     * 写入新的加盐摘要，同时清零失败计数与锁定状态：
     * 管理员重置口令后旧口令立即失效，被锁定的账号也随之解锁。
     */
    public int updatePasswordHash(Connection conn, Long id, String passwordHash, String passwordSalt)
            throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_user SET password_hash = ?, password_salt = ?, failed_login_count = 0, locked_until = NULL "
                        + "WHERE id = ?",
                passwordHash, passwordSalt, id);
    }

    /** 更新连续登录失败次数与锁定截止时间（lockedUntil 为 null 表示清除锁定）。 */
    public int updateLoginState(Connection conn, Long id, int failedLoginCount, Date lockedUntil)
            throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_user SET failed_login_count = ?, locked_until = ? WHERE id = ?",
                failedLoginCount, lockedUntil == null ? null : new Timestamp(lockedUntil.getTime()), id);
    }

    /** 启用状态的管理员数量，用于"至少保留一个管理员"的约束。 */
    public int countEnabledAdmins(Connection conn) throws SQLException {
        Integer n = JdbcTemplate.queryOne(conn,
                "SELECT COUNT(*) FROM tb_user WHERE role = 'ADMIN' AND enabled = 1",
                new RowMapper<Integer>() {
                    @Override
                    public Integer map(ResultSet rs) throws SQLException {
                        return rs.getInt(1);
                    }
                });
        return n == null ? 0 : n;
    }
}
