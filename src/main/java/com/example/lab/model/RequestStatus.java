package com.example.lab.model;

/**
 * 借用申请状态机：PENDING -> APPROVED -> BORROWED -> RETURNED
 *                          |             |-> OVERDUE -> RETURNED（到期未还自动标记，FR-21）
 *                          |-> REJECTED（审批驳回）
 *                          |-> CANCELLED（申请人在待审批时撤回，FR-14）
 * 状态迁移只允许通过 BorrowService / ReminderService 中带前置状态条件的 SQL 完成，外部不能直接 set。
 */
public enum RequestStatus {
    PENDING("待审批"),
    APPROVED("已批准"),
    REJECTED("已驳回"),
    BORROWED("借用中"),
    OVERDUE("已逾期"),
    RETURNED("已归还"),
    CANCELLED("已撤回");

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getTagClass() {
        switch (this) {
            case PENDING:
                return "warn";
            case APPROVED:
                return "info";
            case BORROWED:
                return "borrowed";
            case OVERDUE:
                return "danger";
            case RETURNED:
                return "ok";
            case CANCELLED:
                return "off";
            default:
                return "off";
        }
    }
}
