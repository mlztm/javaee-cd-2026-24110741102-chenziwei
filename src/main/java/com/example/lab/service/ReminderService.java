package com.example.lab.service;

import com.example.lab.dao.BorrowRequestDAO;
import com.example.lab.dao.DBUtil;
import com.example.lab.dao.NotificationDAO;
import com.example.lab.dao.OperationLogDAO;
import com.example.lab.model.BorrowRequest;
import com.example.lab.model.Notification;
import com.example.lab.model.NotificationType;
import com.example.lab.model.OperationLog;
import com.example.lab.model.RequestStatus;
import com.example.lab.model.User;
import com.example.lab.model.UserRole;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 到期提醒与逾期标记（FR-21）。
 *
 * 业务规则：
 *   R10 借用中（BORROWED）且应还日期早于今天的申请，由定时扫描自动迁移为 OVERDUE（已逾期），
 *       同一笔只迁移一次、只写一条「逾期标记」日志、只发一条逾期提醒；逾期后仍可归还入库；
 *   R11 借用中且应还日期在「今天 ~ 今天 + 2 天」内的申请，生成一条到期前提醒；
 *   R12 同一申请同一类型（DUE_SOON / OVERDUE）只生成一条提醒（tb_notification 唯一键兜底）；
 *       提醒只面向申请人（站内提醒，不发送短信/邮件）；归还后该申请未读的提醒自动标为已读。
 *
 * 幂等与并发：整个扫描在一个事务内完成，候选行用 SELECT ... FOR UPDATE 锁定；
 * 状态迁移带 WHERE status='BORROWED' 前置条件；提醒「先查后插」且查询用锁定读，
 * 因此定时任务与管理员手动触发同时执行、或应用重启后重复扫描，都不会重复标记或重复提醒。
 */
public class ReminderService {

    private final BorrowRequestDAO borrowRequestDAO = new BorrowRequestDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final OperationLogDAO logDAO = new OperationLogDAO();

    /** 一次扫描的结果，用于日志与页面提示。 */
    public static class SweepResult {
        private final int overdueMarked;
        private final int dueSoonCreated;

        public SweepResult(int overdueMarked, int dueSoonCreated) {
            this.overdueMarked = overdueMarked;
            this.dueSoonCreated = dueSoonCreated;
        }

        public int getOverdueMarked() {
            return overdueMarked;
        }

        public int getDueSoonCreated() {
            return dueSoonCreated;
        }
    }

    /**
     * 手动触发到期扫描：仅教师与管理员可用（与审批角色一致）。
     * 页面只是提供「立即执行」按钮方便演示与运维，真正的幂等与一致性保证在定时任务与 SQL 里。
     */
    public SweepResult sweep(User operator) throws BusinessException, SQLException {
        if (operator == null || operator.getRole() == null || !operator.getRole().canApprove()) {
            throw new BusinessException("只有管理员或教师可以执行到期扫描");
        }
        return sweep();
    }

    /** 到期扫描（定时任务调用）：逾期标记 + 到期前提醒，同一事务提交。 */
    public SweepResult sweep() throws SQLException {
        LocalDate today = LocalDate.now();
        int overdueMarked = 0;
        int dueSoonCreated = 0;
        try (Connection conn = DBUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1) 逾期标记：先锁候选行，再逐笔迁移状态、写日志、发逾期提醒
                for (BorrowRequest r : borrowRequestDAO.lockOverdue(conn)) {
                    if (borrowRequestDAO.markOverdue(conn, r.getId()) == 0) {
                        continue; // 已被并发归还或另一次扫描处理
                    }
                    overdueMarked++;
                    long overdueDays = ChronoUnit.DAYS.between(r.getExpectedReturnDate().toLocalDate(), today);
                    writeLog(conn, "逾期标记", "系统", "BORROW_REQUEST", r.getId(),
                            r.getEquipmentName() + " × " + r.getQuantity() + "，应还日期 "
                                    + r.getExpectedReturnDate() + "，已逾期 " + overdueDays
                                    + " 天，已自动标记为已逾期并提醒申请人");
                    // 进入逾期后，之前未读的「到期提醒」已被逾期提醒取代，先标为已读再发逾期提醒
                    notificationDAO.markReadByRequest(conn, r.getId());
                    if (!notificationDAO.exists(conn, r.getId(), NotificationType.OVERDUE)) {
                        Notification n = new Notification();
                        n.setUserId(r.getApplicantId());
                        n.setRequestId(r.getId());
                        n.setType(NotificationType.OVERDUE);
                        n.setMessage("你借用的《" + r.getEquipmentName() + "》× " + r.getQuantity()
                                + " 已逾期 " + overdueDays + " 天（应还日期 " + r.getExpectedReturnDate()
                                + "），请尽快归还并联系实验室管理员。");
                        notificationDAO.insert(conn, n);
                    }
                }

                // 2) 到期前提醒：借用中且应还日期在 [今天, 今天 + 2 天] 内
                for (BorrowRequest r : borrowRequestDAO.lockDueSoon(conn, BorrowRequest.REMIND_DAYS_BEFORE)) {
                    if (notificationDAO.exists(conn, r.getId(), NotificationType.DUE_SOON)) {
                        continue;
                    }
                    long left = ChronoUnit.DAYS.between(today, r.getExpectedReturnDate().toLocalDate());
                    String when = left == 0 ? "今天到期" : "还有 " + left + " 天到期";
                    Notification n = new Notification();
                    n.setUserId(r.getApplicantId());
                    n.setRequestId(r.getId());
                    n.setType(NotificationType.DUE_SOON);
                    n.setMessage("你借用的《" + r.getEquipmentName() + "》× " + r.getQuantity()
                            + " 将于 " + r.getExpectedReturnDate() + " 到期（" + when + "），请按时归还。");
                    notificationDAO.insert(conn, n);
                    dueSoonCreated++;
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } catch (RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
        return new SweepResult(overdueMarked, dueSoonCreated);
    }

    /** 当前用户未读提醒（学生的本人提醒、教师/管理员自己的提醒）。 */
    public List<Notification> listUnread(User user) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return notificationDAO.findUnreadByUser(conn, user.getId());
        }
    }

    /** 标记单条提醒已读：只能操作本人的提醒。 */
    public void markRead(User user, long notificationId) throws BusinessException, SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            int rows = notificationDAO.markRead(conn, notificationId, user.getId());
            if (rows == 0) {
                throw new BusinessException("提醒不存在或不属于当前用户");
            }
        }
    }

    /** 把当前用户的全部未读提醒标为已读，返回实际更新条数。 */
    public int markAllRead(User user) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return notificationDAO.markAllRead(conn, user.getId());
        }
    }

    /** 逾期未还数量：学生只统计本人，教师/管理员统计全部（与列表可见范围一致）。 */
    public int countOverdue(User viewer) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return borrowRequestDAO.countByStatus(conn, RequestStatus.OVERDUE, applicantScope(viewer));
        }
    }

    /** 即将到期数量（2 天内）：学生只统计本人，教师/管理员统计全部。 */
    public int countDueSoon(User viewer) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            return borrowRequestDAO.countDueSoon(conn, BorrowRequest.REMIND_DAYS_BEFORE, applicantScope(viewer));
        }
    }

    private Long applicantScope(User viewer) {
        return viewer.getRole() == UserRole.STUDENT ? viewer.getId() : null;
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
}
