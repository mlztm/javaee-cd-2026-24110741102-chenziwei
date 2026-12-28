package com.example.lab.model;

import java.sql.Timestamp;

/**
 * 站内提醒（FR-21）：由到期扫描任务写入，接收人为借用申请人。
 * 同一申请同一类型只有一条（唯一键 request_id + type），已读后保留作历史记录。
 */
public class Notification {
    private Long id;
    private Long userId;
    private Long requestId;
    private NotificationType type;
    private String message;
    private boolean read;
    private Timestamp createTime;
    private Timestamp readTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public void setRequestId(Long requestId) {
        this.requestId = requestId;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public Timestamp getReadTime() {
        return readTime;
    }

    public void setReadTime(Timestamp readTime) {
        this.readTime = readTime;
    }

    public String getTypeLabel() {
        return type == null ? "" : type.getLabel();
    }
}
