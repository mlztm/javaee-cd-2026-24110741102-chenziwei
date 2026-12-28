-- 校园实验室设备借用系统 建库建表脚本
-- JavaEE8 + Tomcat9 + MySQL8.0，字符集统一 utf8mb4
CREATE DATABASE IF NOT EXISTS lab_equipment
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE lab_equipment;

DROP TABLE IF EXISTS tb_notification;
DROP TABLE IF EXISTS tb_operation_log;
DROP TABLE IF EXISTS tb_borrow_request;
DROP TABLE IF EXISTS tb_equipment;
DROP TABLE IF EXISTS tb_user;

CREATE TABLE tb_user (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    username     VARCHAR(30) NOT NULL COMMENT '登录名',
    password_hash CHAR(64)   NOT NULL COMMENT '口令摘要：PBKDF2-HMAC-SHA256 十六进制；兼容旧版无盐 SHA-256',
    display_name VARCHAR(30) NOT NULL COMMENT '姓名',
    role         VARCHAR(10) NOT NULL COMMENT 'ADMIN/TEACHER/STUDENT',
    student_no   VARCHAR(20) DEFAULT NULL COMMENT '学号，教职工为空',
    enabled      TINYINT     NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后不可登录）',
    password_salt VARCHAR(32) DEFAULT NULL COMMENT '口令盐（16 字节随机数十六进制）；NULL 表示旧版无盐摘要，登录成功后自动升级',
    failed_login_count INT   NOT NULL DEFAULT 0 COMMENT '连续登录失败次数，登录成功或触发锁定时清零',
    locked_until DATETIME    DEFAULT NULL COMMENT '锁定截止时间；NULL 或早于当前时间表示未锁定',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

CREATE TABLE tb_equipment (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    name               VARCHAR(60) NOT NULL COMMENT '设备名称',
    category           VARCHAR(30) NOT NULL COMMENT '类别',
    lab_room           VARCHAR(30) NOT NULL COMMENT '存放实验室',
    total_quantity     INT         NOT NULL COMMENT '总库存',
    available_quantity INT         NOT NULL COMMENT '当前可借数量',
    status             VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE'
                       COMMENT 'AVAILABLE/LOW_STOCK/OUT_OF_STOCK/UNDER_REPAIR',
    version            INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    create_time        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_equipment_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='设备台账';

CREATE TABLE tb_borrow_request (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    equipment_id         BIGINT       NOT NULL,
    equipment_name       VARCHAR(60)  NOT NULL COMMENT '冗余设备名，便于历史追溯',
    applicant_id         BIGINT       NOT NULL COMMENT '申请人用户ID',
    applicant            VARCHAR(30)  NOT NULL,
    student_no           VARCHAR(20)  NOT NULL,
    quantity             INT          NOT NULL,
    reason               VARCHAR(300) NOT NULL,
    expected_borrow_date DATE         NOT NULL,
    expected_return_date DATE         NOT NULL,
    status               VARCHAR(20)  NOT NULL
                         COMMENT 'PENDING/APPROVED/REJECTED/BORROWED/OVERDUE/RETURNED/CANCELLED',
    approver             VARCHAR(30)  DEFAULT NULL,
    approval_comment     VARCHAR(300) DEFAULT NULL,
    applied_at           DATETIME     NOT NULL,
    approved_at          DATETIME     DEFAULT NULL,
    returned_at          DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_borrow_status (status),
    KEY idx_borrow_equipment (equipment_id),
    KEY idx_borrow_applicant (applicant_id, status),
    KEY idx_borrow_applied (applied_at),
    CONSTRAINT fk_borrow_equipment FOREIGN KEY (equipment_id)
        REFERENCES tb_equipment (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='借用申请';

CREATE TABLE tb_operation_log (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    action      VARCHAR(30) NOT NULL COMMENT '动作名称',
    operator    VARCHAR(30) NOT NULL COMMENT '操作人显示名',
    target_type VARCHAR(30) NOT NULL,
    target_id   BIGINT      DEFAULT NULL,
    detail      VARCHAR(300) NOT NULL,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_log_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';

CREATE TABLE tb_notification (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL COMMENT '接收人（借用申请人）用户ID',
    request_id  BIGINT       NOT NULL COMMENT '关联借用申请ID',
    type        VARCHAR(20)  NOT NULL COMMENT 'DUE_SOON 到期前提醒 / OVERDUE 逾期提醒',
    message     VARCHAR(300) NOT NULL COMMENT '提醒内容',
    is_read     TINYINT      NOT NULL DEFAULT 0 COMMENT '0 未读 / 1 已读',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_time   DATETIME     DEFAULT NULL COMMENT '标记已读时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_request_type (request_id, type),
    KEY idx_notification_user (user_id, is_read),
    CONSTRAINT fk_notification_request FOREIGN KEY (request_id)
        REFERENCES tb_borrow_request (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内到期/逾期提醒';
