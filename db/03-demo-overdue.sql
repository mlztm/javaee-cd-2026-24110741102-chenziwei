-- 演示预置数据：一条已逾期的借用申请（答辩 / 录屏用，免去现场用 SQL 模拟到期）
--
-- 用途：演示前在已重建的演示库上执行一次，打开网站即可看到：
--   * 学生「我的借用申请」顶部有一条未读逾期提醒，列表有一条「已逾期」记录；
--   * 教师 / 管理员的借用申请列表和统计卡里有一条逾期未还记录；
--   * 操作日志里保留 提交申请 → 审批通过 → 确认借出 → 逾期标记 的完整链路。
-- 说明：
--   1. 本脚本不属于测试数据基线（测试基线仍是 db/02-data.sql 的 4 用户 / 6 设备 / 0 申请）；
--   2. 可重复执行：先按申请理由清理上一次的预置记录并恢复设备可用数，再重新写入；
--   3. 预置记录使用的设备是「可编程直流电源」× 2（不占用「数字示波器」，避免影响主线演示）；
--   4. 应还日期为「昨天」，逾期天数固定为 1 天；通知文案与 ReminderService 逾期提醒保持一致。
USE lab_equipment;

SET @student_id := (SELECT id FROM tb_user WHERE username = 'student');
SET @teacher_id := (SELECT id FROM tb_user WHERE username = 'teacher');
SET @eq_id := (SELECT id FROM tb_equipment WHERE name = '可编程直流电源');

START TRANSACTION;

-- 1) 清理上一次的预置记录（按 申请人 + 设备 + 固定申请理由 识别），并恢复设备可用数
DELETE n FROM tb_notification n
JOIN tb_borrow_request r ON n.request_id = r.id
WHERE r.applicant_id = @student_id
  AND r.equipment_id = @eq_id
  AND r.reason = '电子技术课程设计实验用电源';

DELETE l FROM tb_operation_log l
WHERE l.target_type = 'BORROW_REQUEST'
  AND l.target_id IN (
      SELECT id FROM tb_borrow_request
      WHERE applicant_id = @student_id
        AND equipment_id = @eq_id
        AND reason = '电子技术课程设计实验用电源'
  );

UPDATE tb_equipment e
JOIN tb_borrow_request r ON r.equipment_id = e.id
SET e.available_quantity = LEAST(e.total_quantity, e.available_quantity + r.quantity),
    e.version = e.version + 1
WHERE r.applicant_id = @student_id
  AND r.equipment_id = @eq_id
  AND r.reason = '电子技术课程设计实验用电源'
  AND r.status IN ('APPROVED', 'BORROWED', 'OVERDUE');

DELETE FROM tb_borrow_request
WHERE applicant_id = @student_id
  AND equipment_id = @eq_id
  AND reason = '电子技术课程设计实验用电源';

-- 恢复设备状态派生（维修优先；否则按 Q = floor(total/3) 派生）
UPDATE tb_equipment
SET status = CASE
        WHEN status = 'UNDER_REPAIR' THEN 'UNDER_REPAIR'
        WHEN available_quantity = 0 THEN 'OUT_OF_STOCK'
        WHEN available_quantity <= FLOOR(total_quantity / 3) THEN 'LOW_STOCK'
        ELSE 'AVAILABLE'
    END
WHERE id = @eq_id;

-- 2) 写入一条已逾期的借用申请：4 天前借出，应还日期为昨天（逾期 1 天）
INSERT INTO tb_borrow_request
    (equipment_id, equipment_name, applicant_id, applicant, student_no, quantity, reason,
     expected_borrow_date, expected_return_date, status, approver, approval_comment,
     applied_at, approved_at, returned_at)
SELECT e.id, e.name, u.id, u.display_name, u.student_no, 2,
       '电子技术课程设计实验用电源',
       DATE_SUB(CURDATE(), INTERVAL 4 DAY),
       DATE_SUB(CURDATE(), INTERVAL 1 DAY),
       'OVERDUE', t.display_name, '同意借用，请按时归还',
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY), '09:15:00'),
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 4 DAY), '10:02:00'),
       NULL
FROM tb_equipment e
JOIN tb_user u ON u.username = 'student'
JOIN tb_user t ON t.username = 'teacher'
WHERE e.id = @eq_id;

SET @req_id := LAST_INSERT_ID();

-- 3) 审批通过时已扣减可借库存（5 → 3），设备状态按数量重新派生
UPDATE tb_equipment
SET status = CASE
        WHEN available_quantity - 2 <= 0 THEN 'OUT_OF_STOCK'
        WHEN available_quantity - 2 <= FLOOR(total_quantity / 3) THEN 'LOW_STOCK'
        ELSE 'AVAILABLE'
    END,
    available_quantity = available_quantity - 2,
    version = version + 1
WHERE id = @eq_id
  AND available_quantity >= 2;

-- 4) 逾期提醒（未读），文案与 ReminderService 生成的一致
INSERT INTO tb_notification (user_id, request_id, type, message, is_read, create_time, read_time)
SELECT @student_id, @req_id, 'OVERDUE',
       CONCAT('你借用的《', e.name, '》× 2 已逾期 1 天（应还日期 ',
              DATE_SUB(CURDATE(), INTERVAL 1 DAY), '），请尽快归还并联系实验室管理员。'),
       0, NOW(), NULL
FROM tb_equipment e
WHERE e.id = @eq_id;

-- 5) 操作日志：提交申请 → 审批通过 → 确认借出 → 逾期标记
INSERT INTO tb_operation_log (action, operator, target_type, target_id, detail, create_time)
SELECT '提交申请', u.display_name, 'BORROW_REQUEST', @req_id,
       CONCAT(e.name, ' × 2，', DATE_SUB(CURDATE(), INTERVAL 4 DAY), ' 至 ',
              DATE_SUB(CURDATE(), INTERVAL 1 DAY)),
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY), '09:15:00')
FROM tb_equipment e, tb_user u
WHERE e.id = @eq_id AND u.username = 'student';

INSERT INTO tb_operation_log (action, operator, target_type, target_id, detail, create_time)
SELECT '审批通过', t.display_name, 'BORROW_REQUEST', @req_id,
       CONCAT(e.name, ' × 2，剩余可借 ', e.available_quantity, '，状态 ',
              CASE e.status WHEN 'AVAILABLE' THEN '可借用' WHEN 'LOW_STOCK' THEN '库存紧张'
                            WHEN 'OUT_OF_STOCK' THEN '已借完' ELSE '维修中' END),
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 4 DAY), '10:02:00')
FROM tb_equipment e, tb_user t
WHERE e.id = @eq_id AND t.username = 'teacher';

INSERT INTO tb_operation_log (action, operator, target_type, target_id, detail, create_time)
SELECT '确认借出', t.display_name, 'BORROW_REQUEST', @req_id,
       '设备已交予申请人',
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 4 DAY), '14:20:00')
FROM tb_user t
WHERE t.username = 'teacher';

INSERT INTO tb_operation_log (action, operator, target_type, target_id, detail, create_time)
VALUES ('逾期标记', '系统', 'BORROW_REQUEST', @req_id,
        CONCAT('可编程直流电源 × 2，应还日期 ', DATE_SUB(CURDATE(), INTERVAL 1 DAY),
               '，已逾期 1 天，已自动标记为已逾期并提醒申请人'),
        NOW());

COMMIT;

-- 6) 验证查询（预期：申请 OVERDUE；设备可借 3、状态 AVAILABLE；通知 1 条未读；日志 4 条）
SELECT id, equipment_name, applicant, quantity, status, expected_borrow_date, expected_return_date
FROM tb_borrow_request WHERE id = @req_id;
SELECT id, name, total_quantity, available_quantity, status FROM tb_equipment WHERE id = @eq_id;
SELECT id, user_id, request_id, type, is_read, message FROM tb_notification WHERE request_id = @req_id;
SELECT id, action, operator, detail, create_time FROM tb_operation_log
WHERE target_type = 'BORROW_REQUEST' AND target_id = @req_id ORDER BY id;
