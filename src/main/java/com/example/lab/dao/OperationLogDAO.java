package com.example.lab.dao;

import com.example.lab.model.OperationLog;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class OperationLogDAO {

    private static final RowMapper<OperationLog> MAPPER = new RowMapper<OperationLog>() {
        @Override
        public OperationLog map(ResultSet rs) throws SQLException {
            OperationLog l = new OperationLog();
            l.setId(rs.getLong("id"));
            l.setAction(rs.getString("action"));
            l.setOperator(rs.getString("operator"));
            l.setTargetType(rs.getString("target_type"));
            l.setTargetId(rs.getObject("target_id") == null ? null : rs.getLong("target_id"));
            l.setDetail(rs.getString("detail"));
            l.setCreateTime(rs.getTimestamp("create_time"));
            return l;
        }
    };

    public long insert(Connection conn, OperationLog log) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_operation_log (action, operator, target_type, target_id, detail) "
                        + "VALUES (?, ?, ?, ?, ?)",
                log.getAction(), log.getOperator(), log.getTargetType(), log.getTargetId(), log.getDetail());
    }

    public List<OperationLog> findLatest(Connection conn, int limit) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_operation_log ORDER BY id DESC LIMIT ?", MAPPER, limit);
    }

    /**
     * 日志查询页：动作、操作人（模糊）、时间范围三个可选条件，全走 ? 绑定。
     * from / toExclusive 是左闭右开区间，toExclusive 由 Service 把"结束日期 + 1 天"算好传入，
     * 这样能直接命中 idx_log_time，不用对 create_time 套 DATE() 函数。
     */
    public List<OperationLog> search(Connection conn, String action, String operator,
                                     java.sql.Timestamp from, java.sql.Timestamp toExclusive,
                                     int offset, int limit) throws SQLException {
        List<Object> args = new ArrayList<Object>();
        String where = buildWhere(action, operator, from, toExclusive, args);
        args.add(limit);
        args.add(offset);
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_operation_log" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                MAPPER, args.toArray());
    }

    public long count(Connection conn, String action, String operator,
                      java.sql.Timestamp from, java.sql.Timestamp toExclusive) throws SQLException {
        List<Object> args = new ArrayList<Object>();
        String where = buildWhere(action, operator, from, toExclusive, args);
        Long n = JdbcTemplate.queryOne(conn,
                "SELECT COUNT(*) FROM tb_operation_log" + where,
                new RowMapper<Long>() {
                    @Override
                    public Long map(ResultSet rs) throws SQLException {
                        return rs.getLong(1);
                    }
                }, args.toArray());
        return n == null ? 0L : n;
    }

    /** 动作下拉框的候选项：取库里出现过的动作，避免页面和日志写入口脱节。 */
    public List<String> distinctActions(Connection conn) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT DISTINCT action FROM tb_operation_log ORDER BY action",
                new RowMapper<String>() {
                    @Override
                    public String map(ResultSet rs) throws SQLException {
                        return rs.getString(1);
                    }
                });
    }

    private String buildWhere(String action, String operator, java.sql.Timestamp from,
                              java.sql.Timestamp toExclusive, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (action != null && !action.trim().isEmpty()) {
            where.append(" AND action = ?");
            args.add(action.trim());
        }
        if (operator != null && !operator.trim().isEmpty()) {
            where.append(" AND operator LIKE ?");
            args.add("%" + operator.trim() + "%");
        }
        if (from != null) {
            where.append(" AND create_time >= ?");
            args.add(from);
        }
        if (toExclusive != null) {
            where.append(" AND create_time < ?");
            args.add(toExclusive);
        }
        return where.toString();
    }
}
