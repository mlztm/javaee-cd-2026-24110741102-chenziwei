package com.example.lab.model;

/** 热门设备 Top N 的一行（FR-24）：在维度统计基础上带设备 ID、类别与实验室。 */
public class HotEquipmentStat extends DimensionStat {

    private long equipmentId;
    private String category;
    private String labRoom;

    public long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getLabRoom() {
        return labRoom;
    }

    public void setLabRoom(String labRoom) {
        this.labRoom = labRoom;
    }
}
