package com.example.lab.dao;

import com.example.lab.model.Notification;
import com.example.lab.model.NotificationType;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * 站内提醒（FR-21）数据访问。只追加 + 标记已读，不删除。
 */
public class NotificationDAO {

    private static final RowMapper<Notification> MAPPER = new RowMapper<Notification>() {
        @Override
        public Notification map(ResultSet rs) throws SQLException {
            Notification n = new Notification();
            n.setId(rs.getLong("id"));
            n.setUserId(rs.getLong("user_id"));
            n.setRequestId(rs.getLong("request_id"));
            n.setType(NotificationType.valueOf(rs.getString("type")));
            n.setMessage(rs.getString("message"));
            n.setRead(rs.getInt("is_read") == 1);
            n.setCreateTime(rs.getTimestamp("create_time"));
            n.setReadTime(rs.getTimestamp("read_time"));
            return n;
        }
    };

    /**
     * 同一申请同一类型是否已提醒过。使用 FOR UPDATE 锁定读：
     * 并发扫描（定时任务与手动触发同时执行）时需要读到对方刚提交的提醒，普通 SELECT 在
     * REPEATABLE READ 下可能沿用旧快照而漏判，进而撞上唯一键导致整笔扫描回滚。
     */
    public boolean exists(Connection conn, Long requestId, NotificationType type) throws SQLException {
        Long id = JdbcTemplate.queryOne(conn,
                "SELECT id FROM tb_notification WHERE request_id = ? AND type = ? FOR UPDATE",
                new RowMapper<Long>() {
                    @Override
                    public Long map(ResultSet rs) throws SQLException {
                        return rs.getLong(1);
                    }
                }, requestId, type.name());
        return id != null;
    }

    public long insert(Connection conn, Notification n) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_notification (user_id, request_id, type, message, is_read) VALUES (?, ?, ?, ?, 0)",
                n.getUserId(), n.getRequestId(), n.getType().name(), n.getMessage());
    }

    /** 当前用户未读提醒，新的在前。 */
    public List<Notification> findUnreadByUser(Connection conn, Long userId) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_notification WHERE user_id = ? AND is_read = 0 ORDER BY id DESC",
                MAPPER, userId);
    }

    /** 标记单条已读：WHERE 同时限定 user_id，防止把别人的提醒标为已读。 */
    public int markRead(Connection conn, Long id, Long userId) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_notification SET is_read = 1, read_time = NOW() WHERE id = ? AND user_id = ?",
                id, userId);
    }

    public int markAllRead(Connection conn, Long userId) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_notification SET is_read = 1, read_time = NOW() WHERE user_id = ? AND is_read = 0",
                userId);
    }

    /** 申请归还后，把该申请尚未读的提醒一并标为已读，避免再看到「请按时归还」的过期提醒。 */
    public int markReadByRequest(Connection conn, Long requestId) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_notification SET is_read = 1, read_time = NOW() WHERE request_id = ? AND is_read = 0",
                requestId);
    }
}
