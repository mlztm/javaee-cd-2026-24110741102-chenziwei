package com.example.lab.dao;

import com.example.lab.model.Equipment;
import com.example.lab.model.EquipmentStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class EquipmentDAO {

    private static final RowMapper<Equipment> MAPPER = new RowMapper<Equipment>() {
        @Override
        public Equipment map(ResultSet rs) throws SQLException {
            Equipment e = new Equipment();
            e.setId(rs.getLong("id"));
            e.setName(rs.getString("name"));
            e.setCategory(rs.getString("category"));
            e.setLabRoom(rs.getString("lab_room"));
            e.setTotalQuantity(rs.getInt("total_quantity"));
            e.setAvailableQuantity(rs.getInt("available_quantity"));
            e.setStatus(EquipmentStatus.valueOf(rs.getString("status")));
            e.setVersion(rs.getInt("version"));
            e.setCreateTime(rs.getTimestamp("create_time"));
            return e;
        }
    };

    public List<Equipment> findAll(Connection conn, String keyword) throws SQLException {
        String base = "SELECT * FROM tb_equipment ";
        if (keyword == null || keyword.trim().isEmpty()) {
            return JdbcTemplate.query(conn, base + "ORDER BY id", MAPPER);
        }
        String like = "%" + keyword.trim() + "%";
        return JdbcTemplate.query(conn,
                base + "WHERE name LIKE ? OR category LIKE ? OR lab_room LIKE ? ORDER BY id",
                MAPPER, like, like, like);
    }

    public Equipment findById(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.queryOne(conn, "SELECT * FROM tb_equipment WHERE id = ?", MAPPER, id);
    }

    /**
     * 只允许在可借状态且库存足够时扣减，并在 SQL 里用乐观锁版本号兜底。
     * 返回受影响行数：0 表示被别人抢先改了，Service 会据此回滚。
     */
    public int decreaseAvailable(Connection conn, Long id, int quantity, int version) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET available_quantity = available_quantity - ?, "
                        + "version = version + 1 WHERE id = ? AND version = ? "
                        + "AND available_quantity >= ?",
                quantity, id, version, quantity);
    }

    public int increaseAvailable(Connection conn, Long id, int quantity) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET available_quantity = available_quantity + ?, "
                        + "version = version + 1 WHERE id = ? AND available_quantity + ? <= total_quantity",
                quantity, id, quantity);
    }

    public int updateStatus(Connection conn, Long id, EquipmentStatus status) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET status = ? WHERE id = ?", status.name(), id);
    }

    /** 台账新增：可借数量初始等于总库存，状态由 Service 按数量派生后一起写入。 */
    public long insert(Connection conn, Equipment e) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_equipment (name, category, lab_room, total_quantity, available_quantity, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                e.getName(), e.getCategory(), e.getLabRoom(), e.getTotalQuantity(),
                e.getAvailableQuantity(), e.getStatus().name());
    }

    /**
     * 台账编辑：基础信息 + 总库存 + 可借数量 + 派生状态一次写完，
     * 带版本号条件，防止管理员与审批/归还操作并发时互相覆盖。
     */
    public int updateLedger(Connection conn, Equipment e) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET name = ?, category = ?, lab_room = ?, total_quantity = ?, "
                        + "available_quantity = ?, status = ?, version = version + 1 "
                        + "WHERE id = ? AND version = ?",
                e.getName(), e.getCategory(), e.getLabRoom(), e.getTotalQuantity(),
                e.getAvailableQuantity(), e.getStatus().name(), e.getId(), e.getVersion());
    }

    /** 置为维修中：已是维修中的不重复改，返回 0 由 Service 给出业务提示。 */
    public int markUnderRepair(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET status = 'UNDER_REPAIR', version = version + 1 "
                        + "WHERE id = ? AND status <> 'UNDER_REPAIR'", id);
    }

    /** 恢复可借：只允许把维修中的设备改回派生状态。 */
    public int restoreFromRepair(Connection conn, Long id, EquipmentStatus status, int version)
            throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_equipment SET status = ?, version = version + 1 "
                        + "WHERE id = ? AND version = ? AND status = 'UNDER_REPAIR'",
                status.name(), id, version);
    }
}
