package com.example.lab.dao;

import com.example.lab.model.BorrowRequest;
import com.example.lab.model.RequestStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BorrowRequestDAO {

    private static final RowMapper<BorrowRequest> MAPPER = new RowMapper<BorrowRequest>() {
        @Override
        public BorrowRequest map(ResultSet rs) throws SQLException {
            BorrowRequest r = new BorrowRequest();
            r.setId(rs.getLong("id"));
            r.setEquipmentId(rs.getLong("equipment_id"));
            r.setEquipmentName(rs.getString("equipment_name"));
            r.setApplicantId(rs.getLong("applicant_id"));
            r.setApplicant(rs.getString("applicant"));
            r.setStudentNo(rs.getString("student_no"));
            r.setQuantity(rs.getInt("quantity"));
            r.setReason(rs.getString("reason"));
            r.setExpectedBorrowDate(rs.getDate("expected_borrow_date"));
            r.setExpectedReturnDate(rs.getDate("expected_return_date"));
            r.setStatus(RequestStatus.valueOf(rs.getString("status")));
            r.setApprover(rs.getString("approver"));
            r.setApprovalComment(rs.getString("approval_comment"));
            r.setAppliedAt(rs.getTimestamp("applied_at"));
            r.setApprovedAt(rs.getTimestamp("approved_at"));
            r.setReturnedAt(rs.getTimestamp("returned_at"));
            return r;
        }
    };

    public long insert(Connection conn, BorrowRequest r) throws SQLException {
        return JdbcTemplate.insert(conn,
                "INSERT INTO tb_borrow_request (equipment_id, equipment_name, applicant_id, applicant, "
                        + "student_no, quantity, reason, expected_borrow_date, expected_return_date, "
                        + "status, applied_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                r.getEquipmentId(), r.getEquipmentName(), r.getApplicantId(), r.getApplicant(),
                r.getStudentNo(), r.getQuantity(), r.getReason(), r.getExpectedBorrowDate(),
                r.getExpectedReturnDate(), r.getStatus().name(), r.getAppliedAt());
    }

    public BorrowRequest findById(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.queryOne(conn, "SELECT * FROM tb_borrow_request WHERE id = ?", MAPPER, id);
    }

    /**
     * 列表查询。applicantId 不为空时只返回该用户的申请——这是学生越权查看他人申请的第一道闸；
     * status 为空表示不限状态。两个条件都走 ? 占位，不做字符串拼接。
     */
    public List<BorrowRequest> find(Connection conn, Long applicantId, RequestStatus status)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM tb_borrow_request WHERE 1 = 1");
        List<Object> args = new ArrayList<Object>();
        if (applicantId != null) {
            sql.append(" AND applicant_id = ?");
            args.add(applicantId);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            args.add(status.name());
        }
        sql.append(" ORDER BY id DESC");
        return JdbcTemplate.query(conn, sql.toString(), MAPPER, args.toArray());
    }

    /** 状态迁移带前置状态条件，避免重复审批或重复归还。 */
    public int approve(Connection conn, Long id, String approver, String comment) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'APPROVED', approver = ?, approval_comment = ?, "
                        + "approved_at = NOW() WHERE id = ? AND status = 'PENDING'",
                approver, comment, id);
    }

    public int reject(Connection conn, Long id, String approver, String comment) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'REJECTED', approver = ?, approval_comment = ?, "
                        + "approved_at = NOW() WHERE id = ? AND status = 'PENDING'",
                approver, comment, id);
    }

    public int markBorrowed(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'BORROWED' WHERE id = ? AND status = 'APPROVED'", id);
    }

    /** 归还：借用中或已逾期都可归还（FR-21 逾期后仍走归还入库）。 */
    public int markReturned(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'RETURNED', returned_at = NOW() "
                        + "WHERE id = ? AND status IN ('BORROWED', 'OVERDUE')", id);
    }

    /**
     * 申请人撤回本人的待审批申请（FR-14）。WHERE 里同时限定 status 与 applicant_id：
     * 既挡住越权撤回他人申请，也保证与审批并发的撤回只有一方能生效。
     */
    public int cancel(Connection conn, Long id, Long applicantId) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'CANCELLED' "
                        + "WHERE id = ? AND status = 'PENDING' AND applicant_id = ?",
                id, applicantId);
    }

    /**
     * 查询同一申请人对同一设备、时间段重叠且仍有效的申请（FR-15）。
     * 有效状态为 PENDING / APPROVED / BORROWED / OVERDUE（已逾期仍未归还，仍视为有效申请）；日期按闭区间判断重叠：
     * 已有借用开始 <= 新借用结束 且 已有借用结束 >= 新借用开始。
     * 使用锁定读（FOR UPDATE）：在 InnoDB 可重复读隔离级别下普通 SELECT 会沿用事务
     * 开始时的旧快照，看不到并发事务刚提交的申请；锁定读总是读最新已提交数据，
     * 配合 apply 中先锁申请人行，保证并发提交时重叠校验能看到对方刚插入的记录。
     */
    public List<BorrowRequest> findOverlapping(Connection conn, Long applicantId, Long equipmentId,
                                               java.sql.Date start, java.sql.Date end) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_borrow_request WHERE applicant_id = ? AND equipment_id = ? "
                        + "AND status IN ('PENDING', 'APPROVED', 'BORROWED', 'OVERDUE') "
                        + "AND expected_borrow_date <= ? AND expected_return_date >= ? "
                        + "ORDER BY expected_borrow_date, id FOR UPDATE",
                MAPPER, applicantId, equipmentId, end, start);
    }

    /**
     * 到期未还的借用中申请（FR-21 扫描用）：应还日期早于今天。
     * 使用 FOR UPDATE 锁定候选行：扫描与并发归还、或两个扫描事务同时执行时在此串行化。
     */
    public List<BorrowRequest> lockOverdue(Connection conn) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_borrow_request WHERE status = 'BORROWED' "
                        + "AND expected_return_date < CURDATE() ORDER BY id FOR UPDATE",
                MAPPER);
    }

    /** 标记逾期：带前置状态条件，天然幂等，重复扫描不会重复计数或重复写日志。 */
    public int markOverdue(Connection conn, Long id) throws SQLException {
        return JdbcTemplate.update(conn,
                "UPDATE tb_borrow_request SET status = 'OVERDUE' WHERE id = ? AND status = 'BORROWED'", id);
    }

    /**
     * 即将到期（含今天）的借用中申请（FR-21 到期前提醒用）：今天 <= 应还日期 <= 今天 + days。
     * days 来自常量 BorrowRequest.REMIND_DAYS_BEFORE，非用户输入。
     */
    public List<BorrowRequest> lockDueSoon(Connection conn, int days) throws SQLException {
        return JdbcTemplate.query(conn,
                "SELECT * FROM tb_borrow_request WHERE status = 'BORROWED' "
                        + "AND expected_return_date >= CURDATE() "
                        + "AND expected_return_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY) "
                        + "ORDER BY expected_return_date, id FOR UPDATE",
                MAPPER, days);
    }

    /** 按状态计数：applicantId 为空统计全部，否则只统计该申请人的（学生视角）。 */
    public int countByStatus(Connection conn, RequestStatus status, Long applicantId) throws SQLException {
        Integer n;
        if (applicantId == null) {
            n = JdbcTemplate.queryOne(conn,
                    "SELECT COUNT(*) FROM tb_borrow_request WHERE status = ?",
                    new RowMapper<Integer>() {
                        @Override
                        public Integer map(ResultSet rs) throws SQLException {
                            return rs.getInt(1);
                        }
                    }, status.name());
        } else {
            n = JdbcTemplate.queryOne(conn,
                    "SELECT COUNT(*) FROM tb_borrow_request WHERE status = ? AND applicant_id = ?",
                    new RowMapper<Integer>() {
                        @Override
                        public Integer map(ResultSet rs) throws SQLException {
                            return rs.getInt(1);
                        }
                    }, status.name(), applicantId);
        }
        return n == null ? 0 : n;
    }

    /** 即将到期数量（口径与 lockDueSoon 一致）：applicantId 为空统计全部，否则只统计该申请人的。 */
    public int countDueSoon(Connection conn, int days, Long applicantId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM tb_borrow_request WHERE status = 'BORROWED' "
                + "AND expected_return_date >= CURDATE() "
                + "AND expected_return_date <= DATE_ADD(CURDATE(), INTERVAL ? DAY)";
        Integer n;
        if (applicantId == null) {
            n = JdbcTemplate.queryOne(conn, sql,
                    new RowMapper<Integer>() {
                        @Override
                        public Integer map(ResultSet rs) throws SQLException {
                            return rs.getInt(1);
                        }
                    }, days);
        } else {
            n = JdbcTemplate.queryOne(conn, sql + " AND applicant_id = ?",
                    new RowMapper<Integer>() {
                        @Override
                        public Integer map(ResultSet rs) throws SQLException {
                            return rs.getInt(1);
                        }
                    }, days, applicantId);
        }
        return n == null ? 0 : n;
    }
}
