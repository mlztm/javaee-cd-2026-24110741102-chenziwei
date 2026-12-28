package com.example.lab.service;

import com.example.lab.dao.DBUtil;
import com.example.lab.dao.EquipmentDAO;
import com.example.lab.dao.OperationLogDAO;
import com.example.lab.model.Equipment;
import com.example.lab.model.EquipmentStatus;
import com.example.lab.model.OperationLog;
import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * 设备台账维护（仅管理员）：
 *   - 新增设备时初始可借数量 = 总库存，状态按数量派生；
 *   - 编辑时不得把总库存改到小于"已占用数量"（已占用 = 总库存 - 可借数量，
 *     批准后尚未归还的都算占用），改完重新派生状态；
 *   - 送修 / 恢复可借通过"状态条件更新"保证不会把已借完的设备误标为可借。
 *
 * 所有写操作和操作日志在同一个事务里，和借用流程保持一致的留痕口径。
 */
public class EquipmentService {

    private final EquipmentDAO equipmentDAO = new EquipmentDAO();
    private final OperationLogDAO logDAO = new OperationLogDAO();

    public List<Equipment> list(String keyword) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return equipmentDAO.findAll(conn, keyword);
        }
    }

    public long create(User operator, String name, String category, String labRoom, int totalQuantity)
            throws BusinessException, SQLException {
        requireAdmin(operator);
        validate(name, category, labRoom, totalQuantity);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Equipment e = new Equipment();
                e.setName(name.trim());
                e.setCategory(category.trim());
                e.setLabRoom(labRoom.trim());
                e.setTotalQuantity(totalQuantity);
                e.setAvailableQuantity(totalQuantity);
                e.setStatus(EquipmentStatus.AVAILABLE);
                e.refreshStatus();
                long id = equipmentDAO.insert(conn, e);

                writeLog(conn, "新增设备", operator.getDisplayName(), id,
                        e.getName() + "（" + e.getCategory() + " / " + e.getLabRoom() + "），总库存 " + totalQuantity);
                conn.commit();
                return id;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public void update(User operator, long id, String name, String category, String labRoom, int totalQuantity)
            throws BusinessException, SQLException {
        requireAdmin(operator);
        validate(name, category, labRoom, totalQuantity);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Equipment e = equipmentDAO.findById(conn, id);
                if (e == null) {
                    throw new BusinessException("设备不存在");
                }
                int occupied = e.getTotalQuantity() - e.getAvailableQuantity();
                if (totalQuantity < occupied) {
                    throw new BusinessException("总库存不能小于当前占用数量 " + occupied + "（已批准或已借出未归还）");
                }
                e.setName(name.trim());
                e.setCategory(category.trim());
                e.setLabRoom(labRoom.trim());
                e.setTotalQuantity(totalQuantity);
                e.setAvailableQuantity(totalQuantity - occupied);
                e.refreshStatus(); // 维修中保持维修中，其余按新的可借数量重新派生
                int rows = equipmentDAO.updateLedger(conn, e);
                if (rows == 0) {
                    throw new BusinessException("设备信息已被其他操作修改，请刷新后重试");
                }

                writeLog(conn, "编辑设备", operator.getDisplayName(), id,
                        e.getName() + "：总库存 " + e.getTotalQuantity() + "，可借 " + e.getAvailableQuantity()
                                + "，状态 " + e.getStatus().getLabel());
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

    /** 送修：置为维修中，维修期间不可被申请。 */
    public void setUnderRepair(User operator, long id) throws BusinessException, SQLException {
        requireAdmin(operator);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Equipment e = equipmentDAO.findById(conn, id);
                if (e == null) {
                    throw new BusinessException("设备不存在");
                }
                int rows = equipmentDAO.markUnderRepair(conn, id);
                if (rows == 0) {
                    throw new BusinessException("《" + e.getName() + "》已处于维修中，无需重复送修");
                }
                writeLog(conn, "设备送修", operator.getDisplayName(), id, e.getName() + " 置为维修中");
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

    /** 维修完成：恢复可借，状态按当前可借数量重新派生（不是直接置为可借用）。 */
    public void restore(User operator, long id) throws BusinessException, SQLException {
        requireAdmin(operator);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Equipment e = equipmentDAO.findById(conn, id);
                if (e == null) {
                    throw new BusinessException("设备不存在");
                }
                if (e.getStatus() != EquipmentStatus.UNDER_REPAIR) {
                    throw new BusinessException("《" + e.getName() + "》当前为" + e.getStatus().getLabel() + "，不在维修中");
                }
                e.setStatus(EquipmentStatus.AVAILABLE);
                e.refreshStatus();
                int rows = equipmentDAO.restoreFromRepair(conn, id, e.getStatus(), e.getVersion());
                if (rows == 0) {
                    throw new BusinessException("设备状态已被其他操作修改，请刷新后重试");
                }
                writeLog(conn, "恢复可借", operator.getDisplayName(), id,
                        e.getName() + " 维修完成，可借 " + e.getAvailableQuantity()
                                + "，状态 " + e.getStatus().getLabel());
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
            throw new BusinessException("只有管理员可以维护设备台账");
        }
    }

    private void validate(String name, String category, String labRoom, int totalQuantity)
            throws BusinessException {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 60) {
            throw new BusinessException("设备名称不能为空，且不超过 60 个字");
        }
        if (category == null || category.trim().isEmpty() || category.trim().length() > 30) {
            throw new BusinessException("设备类别不能为空，且不超过 30 个字");
        }
        if (labRoom == null || labRoom.trim().isEmpty() || labRoom.trim().length() > 30) {
            throw new BusinessException("存放实验室不能为空，且不超过 30 个字");
        }
        if (totalQuantity <= 0 || totalQuantity > 9999) {
            throw new BusinessException("总库存必须在 1 ~ 9999 之间");
        }
    }

    private void writeLog(Connection conn, String action, String operator, Long targetId, String detail)
            throws SQLException {
        OperationLog log = new OperationLog();
        log.setAction(action);
        log.setOperator(operator);
        log.setTargetType("EQUIPMENT");
        log.setTargetId(targetId);
        log.setDetail(detail.length() > 300 ? detail.substring(0, 300) : detail);
        logDAO.insert(conn, log);
    }
}
