package com.example.lab.dao;

import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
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
            return u;
        }
    };

    public User findByUsername(Connection conn, String username) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT * FROM tb_user WHERE username = ?", MAPPER, username);
    }

    public User findById(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.queryOne(conn,
                "SELECT * FROM tb_user WHERE id = ?", MAPPER, id);
    }

    /** 用户管理列表：按 id 升序。口令摘要由 Service 在返回前抹掉，不进入页面。 */
    public List<User> findAll(Connection conn) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_user ORDER BY id", MAPPER);
    }

    public long insert(Connection conn, User u) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_user (username, password_hash, display_name, role, student_no, enabled) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                u.getUsername(), u.getPasswordHash(), u.getDisplayName(), u.getRole().name(),
                u.getStudentNo(), u.isEnabled() ? 1 : 0);
    }

    public int updateEnabled(Connection conn, Long id, boolean enabled) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_user SET enabled = ? WHERE id = ?", enabled ? 1 : 0, id);
    }

    public int updatePasswordHash(Connection conn, Long id, String passwordHash) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_user SET password_hash = ? WHERE id = ?", passwordHash, id);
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
