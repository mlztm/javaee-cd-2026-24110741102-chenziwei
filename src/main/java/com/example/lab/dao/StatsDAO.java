package com.example.lab.dao;

import com.example.lab.model.DimensionStat;
import com.example.lab.model.HotEquipmentStat;
import com.example.lab.model.StatsReport;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 借用统计报表查询（FR-24）。
 *
 * 约定：
 *   - 时间范围按申请提交时间 tb_borrow_request.applied_at 过滤，左闭右开 [from, toExclusive)，
 *     走 idx_borrow_applied；null 表示该侧不限。
 *   - 汇总与明细使用同一状态口径：借用次数 = BORROWED / OVERDUE / RETURNED 的申请数，
 *     当前借出 = BORROWED / OVERDUE，逾期 = OVERDUE；汇总里的申请总数与待审批数统计全部状态。
 *   - 维度与设备名通过 JOIN tb_equipment 取当前类别与实验室，设备名用申请上的冗余快照。
 *   - 全部条件与 LIMIT 均用 ? 占位，不做字符串拼接。
 */
public class StatsDAO {

    private static final RowMapper<DimensionStat> DIM_MAPPER = new RowMapper<DimensionStat>() {
        @Override
        public DimensionStat map(ResultSet rs) throws SQLException {
            DimensionStat s = new DimensionStat();
            s.setName(rs.getString("name"));
            s.setBorrowCount(rs.getInt("borrow_count"));
            s.setCurrentBorrowed(rs.getInt("current_borrowed"));
            s.setOverdueCount(rs.getInt("overdue_count"));
            s.setTotalQuantity(rs.getInt("total_quantity"));
            return s;
        }
    };

    private static final RowMapper<HotEquipmentStat> HOT_MAPPER = new RowMapper<HotEquipmentStat>() {
        @Override
        public HotEquipmentStat map(ResultSet rs) throws SQLException {
            HotEquipmentStat s = new HotEquipmentStat();
            s.setEquipmentId(rs.getLong("equipment_id"));
            s.setName(rs.getString("equipment_name"));
            s.setCategory(rs.getString("category"));
            s.setLabRoom(rs.getString("lab_room"));
            s.setBorrowCount(rs.getInt("borrow_count"));
            s.setCurrentBorrowed(rs.getInt("current_borrowed"));
            s.setOverdueCount(rs.getInt("overdue_count"));
            s.setTotalQuantity(rs.getInt("total_quantity"));
            return s;
        }
    };

    /** 汇总指标：范围内申请总数、借用次数、当前借出、逾期、待审批。 */
    public StatsReport summary(Connection conn, Timestamp from, Timestamp toExclusive) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS total_applications, "
                        + "SUM(CASE WHEN status IN ('BORROWED', 'OVERDUE', 'RETURNED') THEN 1 ELSE 0 END) AS borrow_count, "
                        + "SUM(CASE WHEN status IN ('BORROWED', 'OVERDUE') THEN 1 ELSE 0 END) AS current_borrowed, "
                        + "SUM(CASE WHEN status = 'OVERDUE' THEN 1 ELSE 0 END) AS overdue_count, "
                        + "SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END) AS pending_count "
                        + "FROM tb_borrow_request WHERE 1 = 1");
        List<Object> args = new ArrayList<Object>();
        appendRange(sql, args, "applied_at", from, toExclusive);
        return JdbcTemplate.queryOne(conn, sql.toString(), new RowMapper<StatsReport>() {
            @Override
            public StatsReport map(ResultSet rs) throws SQLException {
                StatsReport r = new StatsReport();
                r.setTotalApplications(rs.getInt("total_applications"));
                r.setBorrowCount(rs.getInt("borrow_count"));
                r.setCurrentBorrowed(rs.getInt("current_borrowed"));
                r.setOverdueCount(rs.getInt("overdue_count"));
                r.setPendingCount(rs.getInt("pending_count"));
                return r;
            }
        }, args.toArray());
    }

    /** 按设备类别统计借用次数、借用数量、当前借出与逾期，次数降序、类别名升序。 */
    public List<DimensionStat> byCategory(Connection conn, Timestamp from, Timestamp toExclusive)
            throws SQLException {
        return dimension(conn, "e.category", from, toExclusive);
    }

    /** 按存放实验室统计，口径与排序同按类别。 */
    public List<DimensionStat> byLabRoom(Connection conn, Timestamp from, Timestamp toExclusive)
            throws SQLException {
        return dimension(conn, "e.lab_room", from, toExclusive);
    }

    private List<DimensionStat> dimension(Connection conn, String column, Timestamp from, Timestamp toExclusive)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT " + column + " AS name, COUNT(*) AS borrow_count, "
                        + "SUM(CASE WHEN r.status IN ('BORROWED', 'OVERDUE') THEN 1 ELSE 0 END) AS current_borrowed, "
                        + "SUM(CASE WHEN r.status = 'OVERDUE' THEN 1 ELSE 0 END) AS overdue_count, "
                        + "SUM(r.quantity) AS total_quantity "
                        + "FROM tb_borrow_request r JOIN tb_equipment e ON e.id = r.equipment_id "
                        + "WHERE r.status IN ('BORROWED', 'OVERDUE', 'RETURNED')");
        List<Object> args = new ArrayList<Object>();
        appendRange(sql, args, "r.applied_at", from, toExclusive);
        sql.append(" GROUP BY ").append(column)
                .append(" ORDER BY borrow_count DESC, name ASC");
        return JdbcTemplate.query(conn, sql.toString(), DIM_MAPPER, args.toArray());
    }

    /** 热门设备 Top N：按借用次数降序，次数相同按设备名升序，LIMIT 由 Service 归一化后传入。 */
    public List<HotEquipmentStat> hotEquipments(Connection conn, Timestamp from, Timestamp toExclusive, int limit)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT r.equipment_id, r.equipment_name, e.category, e.lab_room, "
                        + "COUNT(*) AS borrow_count, "
                        + "SUM(CASE WHEN r.status IN ('BORROWED', 'OVERDUE') THEN 1 ELSE 0 END) AS current_borrowed, "
                        + "SUM(CASE WHEN r.status = 'OVERDUE' THEN 1 ELSE 0 END) AS overdue_count, "
                        + "SUM(r.quantity) AS total_quantity "
                        + "FROM tb_borrow_request r JOIN tb_equipment e ON e.id = r.equipment_id "
                        + "WHERE r.status IN ('BORROWED', 'OVERDUE', 'RETURNED')");
        List<Object> args = new ArrayList<Object>();
        appendRange(sql, args, "r.applied_at", from, toExclusive);
        sql.append(" GROUP BY r.equipment_id, r.equipment_name, e.category, e.lab_room")
                .append(" ORDER BY borrow_count DESC, r.equipment_name ASC LIMIT ?");
        args.add(Integer.valueOf(limit));
        return JdbcTemplate.query(conn, sql.toString(), HOT_MAPPER, args.toArray());
    }

    /** 统一拼接时间范围条件，列名来自内部常量而非用户输入。 */
    private void appendRange(StringBuilder sql, List<Object> args, String column,
                             Timestamp from, Timestamp toExclusive) {
        if (from != null) {
            sql.append(" AND ").append(column).append(" >= ?");
            args.add(from);
        }
        if (toExclusive != null) {
            sql.append(" AND ").append(column).append(" < ?");
            args.add(toExclusive);
        }
    }
}
