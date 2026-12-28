package com.example.lab.model;

/**
 * 统计报表中的一行维度统计（FR-24）：可按设备类别、按实验室或按设备汇总。
 * 统计口径仅为「已确认借出」的申请，即状态为 BORROWED / OVERDUE / RETURNED；
 * 待审批、已驳回、已撤回不计入借用次数。
 */
public class DimensionStat {

    private String name;
    private int borrowCount;
    private int currentBorrowed;
    private int overdueCount;
    private int totalQuantity;
    private int barPercent;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getBorrowCount() {
        return borrowCount;
    }

    public void setBorrowCount(int borrowCount) {
        this.borrowCount = borrowCount;
    }

    public int getCurrentBorrowed() {
        return currentBorrowed;
    }

    public void setCurrentBorrowed(int currentBorrowed) {
        this.currentBorrowed = currentBorrowed;
    }

    public int getOverdueCount() {
        return overdueCount;
    }

    public void setOverdueCount(int overdueCount) {
        this.overdueCount = overdueCount;
    }

    public int getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(int totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    /** 相对全报表最大值的百分比（0~100），由 Service 统一计算，页面直接用作条形宽度。 */
    public int getBarPercent() {
        return barPercent;
    }

    public void setBarPercent(int barPercent) {
        this.barPercent = barPercent;
    }
}
