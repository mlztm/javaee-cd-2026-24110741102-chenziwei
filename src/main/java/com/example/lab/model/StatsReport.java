package com.example.lab.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 借用统计报表（FR-24）：
 *   - 汇总：范围内申请总数、借用次数、当前借出数、逾期数、待审批数；
 *   - 明细：按设备类别、按实验室、热门设备 Top N。
 * 时间范围按申请提交时间 applied_at 筛选（左闭右开），维度统计只计已确认借出的申请。
 */
public class StatsReport {

    private int totalApplications;
    private int borrowCount;
    private int currentBorrowed;
    private int overdueCount;
    private int pendingCount;
    private List<DimensionStat> categories = new ArrayList<DimensionStat>();
    private List<DimensionStat> labRooms = new ArrayList<DimensionStat>();
    private List<HotEquipmentStat> hotEquipments = new ArrayList<HotEquipmentStat>();
    private int topN;

    public int getTotalApplications() {
        return totalApplications;
    }

    public void setTotalApplications(int totalApplications) {
        this.totalApplications = totalApplications;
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

    public int getPendingCount() {
        return pendingCount;
    }

    public void setPendingCount(int pendingCount) {
        this.pendingCount = pendingCount;
    }

    public List<DimensionStat> getCategories() {
        return categories;
    }

    public void setCategories(List<DimensionStat> categories) {
        this.categories = categories;
    }

    public List<DimensionStat> getLabRooms() {
        return labRooms;
    }

    public void setLabRooms(List<DimensionStat> labRooms) {
        this.labRooms = labRooms;
    }

    public List<HotEquipmentStat> getHotEquipments() {
        return hotEquipments;
    }

    public void setHotEquipments(List<HotEquipmentStat> hotEquipments) {
        this.hotEquipments = hotEquipments;
    }

    public int getTopN() {
        return topN;
    }

    public void setTopN(int topN) {
        this.topN = topN;
    }
}
