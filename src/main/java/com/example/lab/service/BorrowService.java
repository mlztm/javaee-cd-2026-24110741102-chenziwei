package com.example.lab.service;

import com.example.lab.dao.BorrowRequestDAO;
import com.example.lab.dao.DBUtil;
import com.example.lab.dao.EquipmentDAO;
import com.example.lab.dao.NotificationDAO;
import com.example.lab.dao.OperationLogDAO;
import com.example.lab.dao.UserDAO;
import com.example.lab.model.BorrowRequest;
import com.example.lab.model.Equipment;
import com.example.lab.model.OperationLog;
import com.example.lab.model.RequestStatus;
import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 借用业务的核心。所有会改动库存的操作都放在同一个事务里：
 * 先改申请单状态，再改设备库存，任一步失败整笔回滚。
 * 不改库存的驳回与确认借出也显式开启事务（TD-06），保证状态更新与操作日志要么都成功、要么都回滚。
 *
 * 真实业务规则（不是 CRUD）：
 *   R1 借用开始日期不得早于今天；
 *   R2 归还日期必须晚于借用开始日期，且单次借用不超过 30 天；
 *   R3 维修中 / 已借完的设备不可申请，申请数量不得超过当前可借数量；
 *   R4 审批只会作用于 PENDING 申请，重复审批返回"已处理"而不是覆盖；
 *   R5 批准时才真正扣减库存（用乐观锁 version 兜底并发），借出后库存减少、
 *      状态由数量派生为"库存紧张/已借完"，即"设备借出后状态变为不可预约"；
 *   R6 归还时库存加回，且不超过总库存；
 *   R7 学生只能看到自己的申请，只有管理员/教师能审批；
 *   R8 同一申请人对同一设备不得存在时间段重叠的有效申请（PENDING/APPROVED/BORROWED/OVERDUE），
 *      按闭区间判断，首尾日期相同也视为重叠；提交申请时锁申请人行，避免并发绕过；
 *   R9 申请人只能撤回本人 PENDING 状态的申请，撤回后为 CANCELLED，不再可被审批，库存不受影响；
 *   R10 借用中且到期未还的申请由 ReminderService 定时扫描自动转为 OVERDUE（已逾期），
 *      逾期后仍可归还入库；逾期单在归还前仍按有效申请参与重叠判断。
 */
public class BorrowService {

    private final EquipmentDAO equipmentDAO = new EquipmentDAO();
    private final BorrowRequestDAO borrowRequestDAO = new BorrowRequestDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final OperationLogDAO logDAO = new OperationLogDAO();
    private final UserDAO userDAO = new UserDAO();

    public List<Equipment> listEquipment(String keyword) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return equipmentDAO.findAll(conn, keyword);
        }
    }

    public List<BorrowRequest> listRequests(User viewer, RequestStatus status) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            Long applicantId = viewer.getRole() == UserRole.STUDENT ? viewer.getId() : null;
            return borrowRequestDAO.find(conn, applicantId, status);
        }
    }

    public List<OperationLog> recentLogs(int limit) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return logDAO.findLatest(conn, limit);
        }
    }

    /**
     * 提交借用申请。这里只落申请单，不动库存——库存要等审批通过才扣，
     * 否则会出现"提交即占库存、单子被驳回后库存莫名其妙少了"的问题。
     */
    public long apply(User applicant, long equipmentId, int quantity, String reason,
                      String borrowDate, String returnDate) throws BusinessException, SQLException {
        // R1 / R2：日期校验
        LocalDate start = parseDate(borrowDate, "借用开始日期");
        LocalDate end = parseDate(returnDate, "归还日期");
        LocalDate today = LocalDate.now();
        if (start.isBefore(today)) {
            throw new BusinessException("借用开始日期不能早于今天（今天为 " + today + "）");
        }
        if (!end.isAfter(start)) {
            throw new BusinessException("归还日期必须晚于借用开始日期");
        }
        if (end.toEpochDay() - start.toEpochDay() > 30) {
            throw new BusinessException("单次借用最长 30 天，请调整归还日期");
        }
        if (quantity <= 0) {
            throw new BusinessException("申请数量必须大于 0");
        }
        if (reason == null || reason.trim().length() < 5) {
            throw new BusinessException("借用事由至少 5 个字，便于审批人判断用途");
        }

        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Equipment equipment = equipmentDAO.findById(conn, equipmentId);
                if (equipment == null) {
                    throw new BusinessException("设备不存在");
                }
                // R3：状态与库存在申请阶段就先拦一次，避免明显不可能的单子进审批队列
                if (!equipment.canBorrow(quantity)) {
                    throw new BusinessException("《" + equipment.getName() + "》当前" + equipment.getStatus().getLabel()
                            + "，可借 " + equipment.getAvailableQuantity() + " 件，无法申请 " + quantity + " 件");
                }
                // R8：同一申请人对同一设备的有效申请不得与本时段重叠；
                // 先锁申请人行，让同一申请人的并发提交串行执行，避免两笔重叠申请同时通过校验
                userDAO.lockById(conn, applicant.getId());
                Date startDate = Date.valueOf(start);
                Date endDate = Date.valueOf(end);
                List<BorrowRequest> overlaps = borrowRequestDAO.findOverlapping(
                        conn, applicant.getId(), equipment.getId(), startDate, endDate);
                if (!overlaps.isEmpty()) {
                    throw new BusinessException(describeOverlap(overlaps.get(0), overlaps.size()));
                }

                BorrowRequest r = new BorrowRequest();
                r.setEquipmentId(equipment.getId());
                r.setEquipmentName(equipment.getName());
                r.setApplicantId(applicant.getId());
                r.setApplicant(applicant.getDisplayName());
                r.setStudentNo(applicant.getStudentNo() == null ? "" : applicant.getStudentNo());
                r.setQuantity(quantity);
                r.setReason(reason.trim());
                r.setExpectedBorrowDate(startDate);
                r.setExpectedReturnDate(endDate);
                r.setStatus(RequestStatus.PENDING);
                r.setAppliedAt(new Timestamp(System.currentTimeMillis()));
                long id = borrowRequestDAO.insert(conn, r);

                writeLog(conn, "提交申请", applicant.getDisplayName(), "BORROW_REQUEST", id,
                        equipment.getName() + " × " + quantity + "，" + start + " 至 " + end);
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

    /**
     * 撤回本人待审批的申请（FR-14）。提交申请时并未占用库存，所以撤回只改状态、写日志，
     * 不触碰设备库存；条件更新（status='PENDING' AND applicant_id=?）兜底与审批并发的情况。
     */
    public void cancel(User applicant, long requestId) throws BusinessException, SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BorrowRequest r = borrowRequestDAO.findById(conn, requestId);
                if (r == null) {
                    throw new BusinessException("申请单不存在");
                }
                if (applicant.getId() == null || !applicant.getId().equals(r.getApplicantId())) {
                    throw new BusinessException("只能撤回本人的申请");
                }
                if (r.getStatus() != RequestStatus.PENDING) {
                    throw new BusinessException("该申请当前为" + r.getStatus().getLabel()
                            + "，只有待审批的申请可以撤回");
                }
                int changed = borrowRequestDAO.cancel(conn, requestId, applicant.getId());
                if (changed == 0) {
                    throw new BusinessException("申请状态已变化（可能已被审批或已撤回），请刷新后查看");
                }
                writeLog(conn, "撤回申请", applicant.getDisplayName(), "BORROW_REQUEST", requestId,
                        r.getEquipmentName() + " × " + r.getQuantity() + "，" + r.getExpectedBorrowDate()
                                + " 至 " + r.getExpectedReturnDate() + "，申请人主动撤回");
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

    /** 审批通过：改状态 + 扣库存 + 派生设备状态，三步同一事务。 */
    public void approve(User approver, long requestId, String comment) throws BusinessException, SQLException {
        requireApprover(approver);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BorrowRequest r = borrowRequestDAO.findById(conn, requestId);
                if (r == null) {
                    throw new BusinessException("申请单不存在");
                }
                // R4：只有 PENDING 才能审批，重复审批直接被挡住
                int changed = borrowRequestDAO.approve(conn, requestId, approver.getDisplayName(), trim(comment));
                if (changed == 0) {
                    throw new BusinessException("该申请当前为" + r.getStatus().getLabel() + "，不能重复审批");
                }

                Equipment equipment = equipmentDAO.findById(conn, r.getEquipmentId());
                if (equipment == null) {
                    throw new BusinessException("设备已被删除，无法批准");
                }
                // R5：乐观锁扣减，返回 0 说明库存被别的事务改过
                int rows = equipmentDAO.decreaseAvailable(conn, equipment.getId(),
                        r.getQuantity(), equipment.getVersion());
                if (rows == 0) {
                    throw new BusinessException("库存不足或已被其他审批修改，请刷新后重试");
                }

                Equipment latest = equipmentDAO.findById(conn, equipment.getId());
                latest.refreshStatus();  // 借出后由数量派生状态：可用 → 库存紧张 → 已借完
                equipmentDAO.updateStatus(conn, latest.getId(), latest.getStatus());

                writeLog(conn, "审批通过", approver.getDisplayName(), "BORROW_REQUEST", requestId,
                        r.getEquipmentName() + " × " + r.getQuantity() + "，剩余可借 "
                                + latest.getAvailableQuantity() + "，状态 "
                                + latest.getStatus().getLabel());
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

    /**
     * 审批驳回：状态更新与日志同一显式事务（TD-06），避免日志写入失败时状态已改而无法追溯。
     * 驳回不触碰库存（提交申请阶段未占用库存）。
     */
    public void reject(User approver, long requestId, String comment) throws BusinessException, SQLException {
        requireApprover(approver);
        if (comment == null || comment.trim().isEmpty()) {
            throw new BusinessException("驳回必须填写理由");
        }
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int changed = borrowRequestDAO.reject(conn, requestId, approver.getDisplayName(), comment.trim());
                if (changed == 0) {
                    throw new BusinessException("该申请已被处理，不能重复驳回");
                }
                writeLog(conn, "审批驳回", approver.getDisplayName(), "BORROW_REQUEST", requestId, comment.trim());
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

    /**
     * 学生到实验室领到设备后，由管理员/教师标记为"借用中"。
     * 状态更新与日志同一显式事务（TD-06）。
     */
    public void markBorrowed(User operator, long requestId) throws BusinessException, SQLException {
        requireApprover(operator);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int changed = borrowRequestDAO.markBorrowed(conn, requestId);
                if (changed == 0) {
                    throw new BusinessException("只有已批准的申请才能标记为借用中");
                }
                writeLog(conn, "确认借出", operator.getDisplayName(), "BORROW_REQUEST", requestId, "设备已交予申请人");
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

    /**
     * 归还：库存加回 + 状态重新派生。BORROWED 与 OVERDUE（逾期未还）都可归还；
     * 同一事务里把该申请尚未读的到期/逾期提醒标为已读，避免归还后仍弹出「请按时归还」。
     */
    public void returnEquipment(User operator, long requestId) throws BusinessException, SQLException {
        requireApprover(operator);
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BorrowRequest r = borrowRequestDAO.findById(conn, requestId);
                if (r == null) {
                    throw new BusinessException("申请单不存在");
                }
                int changed = borrowRequestDAO.markReturned(conn, requestId);
                if (changed == 0) {
                    throw new BusinessException("该申请当前为" + r.getStatus().getLabel() + "，不能归还");
                }
                int rows = equipmentDAO.increaseAvailable(conn, r.getEquipmentId(), r.getQuantity());
                if (rows == 0) {
                    throw new BusinessException("归还可借数量将超过总库存，请核对台账");
                }
                Equipment latest = equipmentDAO.findById(conn, r.getEquipmentId());
                latest.refreshStatus();
                equipmentDAO.updateStatus(conn, latest.getId(), latest.getStatus());
                notificationDAO.markReadByRequest(conn, requestId);

                long lateDays = ChronoUnit.DAYS.between(r.getExpectedReturnDate().toLocalDate(), LocalDate.now());
                String lateNote = lateDays > 0 ? "，逾期 " + lateDays + " 天归还" : "";
                writeLog(conn, "归还入库", operator.getDisplayName(), "BORROW_REQUEST", requestId,
                        r.getEquipmentName() + " × " + r.getQuantity() + lateNote + "，剩余可借 "
                                + latest.getAvailableQuantity() + "，状态 " + latest.getStatus().getLabel());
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

    private void requireApprover(User user) throws BusinessException {
        if (user == null || !user.getRole().canApprove()) {
            throw new BusinessException("只有管理员或教师可以执行该操作");
        }
    }

    private String describeOverlap(BorrowRequest first, int count) {
        String detail = "该时段（" + first.getExpectedBorrowDate() + " 至 " + first.getExpectedReturnDate()
                + "）已有《" + first.getEquipmentName() + "》的进行中申请 #" + first.getId()
                + "（" + first.getStatus().getLabel() + "），与本次借用日期重叠，请勿重复提交";
        return count > 1 ? detail + "（另有 " + (count - 1) + " 条重叠申请）" : detail;
    }

    private void writeLog(Connection conn, String action, String operator, String targetType,
                          Long targetId, String detail) throws SQLException {
        OperationLog log = new OperationLog();
        log.setAction(action);
        log.setOperator(operator);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail.length() > 300 ? detail.substring(0, 300) : detail);
        logDAO.insert(conn, log);
    }

    private LocalDate parseDate(String text, String field) throws BusinessException {
        try {
            return LocalDate.parse(text.trim());
        } catch (RuntimeException e) {
            throw new BusinessException(field + "格式应为 yyyy-MM-dd");
        }
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
