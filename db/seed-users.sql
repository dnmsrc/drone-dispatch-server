-- ============================================================
-- 无人机派单系统 · C 端用户种子数据（演示用）
-- 库：drone_dispatch
--
-- 用途：管理端 web「用户管理」页（/user/list）与后续订单域联调需要一批可识别的
--   C 端用户。当前 H5 未接入、users 表没有注册入口，空表会让列表页显示「共 0 位用户」，
--   故提供本种子。
--
-- 数据口径：
--   · 显式主键 1001~1006（与原型 seed 的 u1001…u1006 一一对应；显式值会抬高自增值，
--     不影响后续 AUTO_INCREMENT 正常使用）；
--   · 昵称与手机号后 4 位对齐原型 mock-server seed.js，手机号经 GET /api/users 脱敏后
--     恰好是 138****6601 / 137****2209 … 与原型列表展示完全一致；
--   · 性别按 schema 注释落库：0 未知 / 1 男 / 2 女。原型用 0 表示女，本库 0 表示未知，
--     故女性用户存 2，避免语义漂移；
--   · 注册时间取当前时间往前 90 天（同原型「90 天前注册」，演示站不随日期过期）。
--
-- 可重复执行：显式主键 + INSERT IGNORE，重复跑不报错、不覆盖人工修改。
--
-- 前置：先执行 schema.sql 建好 users 表。
-- 执行：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/seed-users.sql
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO users (id, openid, nickname, avatar, phone, gender, created_at) VALUES
    (1001, NULL, '追风的李先生', NULL, '13812346601', 1, NOW(3) - INTERVAL 90 DAY),
    (1002, NULL, '甜甜圈小姐',   NULL, '13712342209', 2, NOW(3) - INTERVAL 90 DAY),
    (1003, NULL, '星辰大海',     NULL, '13912348832', 1, NOW(3) - INTERVAL 90 DAY),
    (1004, NULL, 'Ann',          NULL, '18612343315', 2, NOW(3) - INTERVAL 90 DAY),
    (1005, NULL, '老王不老王',   NULL, '15012347742', 1, NOW(3) - INTERVAL 90 DAY),
    (1006, NULL, '一颗奶糖',     NULL, '15912341180', 2, NOW(3) - INTERVAL 90 DAY);