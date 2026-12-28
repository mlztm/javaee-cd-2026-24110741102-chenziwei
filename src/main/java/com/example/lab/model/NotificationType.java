package com.example.lab.model;

/**
 * 站内提醒类型（FR-21）：
 *   DUE_SOON  到期前提醒：借用中且距应还日期不超过 2 天（含当天）时生成；
 *   OVERDUE   逾期提醒：到期未还、被自动标记为 OVERDUE 时生成。
 * 同一申请同一类型只生成一条（tb_notification 唯一键兜底）。
 */
public enum NotificationType {
    DUE_SOON("到期提醒"),
    OVERDUE("逾期提醒");

    private final String label;

    NotificationType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
