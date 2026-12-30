-- 初始化数据（演示账号口令为 PBKDF2-HMAC-SHA256 加盐摘要，迭代 120000 次；每个账号独立随机盐）
-- 设备演示数据不变量（与《数据库设计说明书》5.2 派生规则一致；脚本末尾有自检查询，正常返回 0）：
--   (1) 0 <= available_quantity <= total_quantity；
--   (2) 记 Q = floor(total_quantity / 3)：OUT_OF_STOCK ⇔ available_quantity = 0；
--       LOW_STOCK ⇔ 0 < available_quantity <= Q；AVAILABLE ⇔ available_quantity > Q；
--       UNDER_REPAIR 为维修优先，不参与数量派生（即使 available_quantity = 0 仍保持维修中）。
USE lab_equipment;

INSERT INTO tb_user (username, password_hash, password_salt, display_name, role, student_no) VALUES
('admin',   '7d07a020b60a59324ad02d6dcbdbbdf61ac35f55271917276a015210b8374865', '8cdca4891e4a4cc372fbeb9a949e4819', '系统管理员', 'ADMIN',   NULL),
('teacher', 'a66a9c2e89181c4debd7319213fa12058825d2f8b3f1e18dedf604349ac5c9cc', 'd4c446b44ab105432f25eb76cf6df461', '王建国',     'TEACHER', NULL),
('student', 'ecf754e9d769495006227b347b539dcd3f8f65da6e11d6c1bbeb99ed57d773fb', '28bee12ab49782da5433dfa481872930', '陈自维',     'STUDENT', '24110741102'),
('liucy',   'be9a18b2378e9fb490eddf3c58adf02decd7d240f3f547677510045d8536d822', '632288a5c99308de1ad1d0b13a0f7792', '刘春雨',     'STUDENT', NULL);

INSERT INTO tb_equipment (name, category, lab_room, total_quantity, available_quantity, status) VALUES
('数字示波器',     '电子测量', 'A302', 4, 4, 'AVAILABLE'),    -- 4/4，Q=1，4>1 → AVAILABLE
('STM32 开发板',   '嵌入式',   'A305', 10, 7, 'AVAILABLE'),   -- 10/7，Q=3，7>3 → AVAILABLE
('3D 打印机',      '机械加工', 'B101', 2, 0, 'OUT_OF_STOCK'), -- 2/0，Q=0，可借为 0 → OUT_OF_STOCK（0<=2 合法）
('高速离心机',     '生物实验', 'C204', 1, 0, 'UNDER_REPAIR'), -- 1/0，送修中：维修优先，不改写为 OUT_OF_STOCK
('激光测距仪',     '电子测量', 'A302', 3, 1, 'LOW_STOCK'),    -- 3/1，Q=1，0<1<=1 → LOW_STOCK
('可编程直流电源', '电子测量', 'A302', 5, 5, 'AVAILABLE');    -- 5/5，Q=1，5>1 → AVAILABLE

-- 数据一致性自检：正常情况下返回 0 行（有违例时列出全部违例记录）
SELECT id, name, total_quantity, available_quantity, status
FROM tb_equipment
WHERE available_quantity < 0
   OR available_quantity > total_quantity
   OR status NOT IN ('AVAILABLE', 'LOW_STOCK', 'OUT_OF_STOCK', 'UNDER_REPAIR')
   OR (status <> 'UNDER_REPAIR' AND (
          (status = 'OUT_OF_STOCK' AND available_quantity <> 0)
       OR (status = 'LOW_STOCK' AND NOT (available_quantity > 0 AND available_quantity <= total_quantity DIV 3))
       OR (status = 'AVAILABLE' AND available_quantity <= total_quantity DIV 3)));
