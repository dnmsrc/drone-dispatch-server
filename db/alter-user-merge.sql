-- ============================================================
-- 无人机派单系统 · 在线库迁移：users 增加账号合并留痕列
-- 库：drone_dispatch    MySQL 8.4
--
-- 背景（详见 docs/账号合并契约.md）：
--   同一个人在微信里和普通浏览器里会各建一个 users 行（openid 与 phone 是同一行账号上的
--   两个身份位）。当用户主动把一个「已被另一账号占用」的身份绑到自己身上时，系统把两个
--   账号并成一个。被并掉的一方不能物理删除：
--     · 订单审计要能查到「这单原本挂在这个 id 下」；
--     · 另一端还拿着旧 token 的会话要能顺着 merged_into 找回主账号（而不是莫名掉线）。
--   因此新增 merged_into / merged_at，把被并账号留成「影子账号」。
--
-- 语义：
--   merged_into IS NULL      → 正常账号（可登录、可承载身份位）
--   merged_into IS NOT NULL  → 影子账号：身份位已迁走（openid/phone 置 NULL），
--                              登录/会话一律重指向 merged_into 指向的主账号
--
-- 幂等性：MySQL 8 的 ALTER TABLE 不支持 ADD COLUMN IF NOT EXISTS，
--   本脚本只执行一次；重复执行会报 Duplicate column name，属预期（说明已迁移过）。
--   db/schema.sql 的 users 建表已同步包含这两列，新环境直接建表即可，不需要跑本脚本。
--
-- 执行（app 账号对本库有 ALL PRIVILEGES，可 DDL）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-user-merge.sql
--
-- 已知待办（不在本迁移内，涉及存量数据清理）：users.phone 目前只有普通索引
--   idx_users_phone，不是唯一索引。按「一个账号一个手机号」的契约，phone 最终应是唯一键；
--   但存量库里若已有重复手机号，直接加 UNIQUE 会失败。上线前应先跑
--   SELECT phone, COUNT(*) FROM users WHERE phone IS NOT NULL AND deleted = 0
--     GROUP BY phone HAVING COUNT(*) > 1; 清完重复再补：
--   ALTER TABLE users ADD UNIQUE KEY uk_users_phone (phone);
--   在那之前，绑手机号的并发安全由 H5AuthService 里的行锁（SELECT ... FOR UPDATE）保证。
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE users
    ADD COLUMN merged_into BIGINT NULL
        COMMENT '账号合并：被并入的主账号 users.id；NULL=正常账号，非 NULL=影子账号（不物理删除，订单审计可追溯）'
        AFTER deleted_at,
    ADD COLUMN merged_at DATETIME(3) NULL
        COMMENT '合并时间'
        AFTER merged_into,
    ADD KEY idx_users_merged_into (merged_into);

-- 核对：应看到 merged_into / merged_at 两列与 idx_users_merged_into 索引
SHOW COLUMNS FROM users LIKE 'merged%';
SHOW INDEX FROM users WHERE Key_name = 'idx_users_merged_into';
