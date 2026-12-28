package com.example.lab.model;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class BorrowRequest {

    /** 到期前提醒窗口（天）：借用中且距应还日期不超过该天数（含当天）时页面与任务均视为「即将到期」。 */
    public static final int REMIND_DAYS_BEFORE = 2;

    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private Long applicantId;
    private String applicant;
    private String studentNo;
    private int quantity;
    private String reason;
    private Date expectedBorrowDate;
    private Date expectedReturnDate;
    private RequestStatus status;
    private String approver;
    private String approvalComment;
    private Timestamp appliedAt;
    private Timestamp approvedAt;
    private Timestamp returnedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public void setEquipmentName(String equipmentName) {
        this.equipmentName = equipmentName;
    }

    public Long getApplicantId() {
        return applicantId;
    }

    public void setApplicantId(Long applicantId) {
        this.applicantId = applicantId;
    }

    public String getApplicant() {
        return applicant;
    }

    public void setApplicant(String applicant) {
        this.applicant = applicant;
    }

    public String getStudentNo() {
        return studentNo;
    }

    public void setStudentNo(String studentNo) {
        this.studentNo = studentNo;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Date getExpectedBorrowDate() {
        return expectedBorrowDate;
    }

    public void setExpectedBorrowDate(Date expectedBorrowDate) {
        this.expectedBorrowDate = expectedBorrowDate;
    }

    public Date getExpectedReturnDate() {
        return expectedReturnDate;
    }

    public void setExpectedReturnDate(Date expectedReturnDate) {
        this.expectedReturnDate = expectedReturnDate;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public String getApprover() {
        return approver;
    }

    public void setApprover(String approver) {
        this.approver = approver;
    }

    public String getApprovalComment() {
        return approvalComment;
    }

    public void setApprovalComment(String approvalComment) {
        this.approvalComment = approvalComment;
    }

    public Timestamp getAppliedAt() {
        return appliedAt;
    }

    public void setAppliedAt(Timestamp appliedAt) {
        this.appliedAt = appliedAt;
    }

    public Timestamp getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(Timestamp approvedAt) {
        this.approvedAt = approvedAt;
    }

    public Timestamp getReturnedAt() {
        return returnedAt;
    }

    public void setReturnedAt(Timestamp returnedAt) {
        this.returnedAt = returnedAt;
    }

    public String getStatusLabel() {
        return status == null ? "" : status.getLabel();
    }

    public String getStatusClass() {
        return status == null ? "off" : status.getTagClass();
    }

    /**
     * 距应还日期的天数：正数表示还剩几天，0 表示今天到期，负数表示已过应还日期。
     * 属于展示层实时派生（不落库）：即使定时扫描尚未运行，列表也不会把已过期的单显示成「还剩 -1 天」。
     */
    public int getDaysUntilDue() {
        if (expectedReturnDate == null) {
            return Integer.MAX_VALUE;
        }
        return (int) ChronoUnit.DAYS.between(LocalDate.now(), expectedReturnDate.toLocalDate());
    }

    /** 逾期天数：仅对已被标记为 OVERDUE 的申请有意义，至少为 1 天。 */
    public int getOverdueDays() {
        if (status != RequestStatus.OVERDUE) {
            return 0;
        }
        int days = -getDaysUntilDue();
        return days < 1 ? 1 : days;
    }

    /** 借用中且已进入到期前提醒窗口（应还日期为今天起 0 ~ REMIND_DAYS_BEFORE 天内）。 */
    public boolean isDueSoon() {
        if (status != RequestStatus.BORROWED || expectedReturnDate == null) {
            return false;
        }
        int days = getDaysUntilDue();
        return days >= 0 && days <= REMIND_DAYS_BEFORE;
    }
}
