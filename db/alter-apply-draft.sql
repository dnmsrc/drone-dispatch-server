-- ============================================================
-- 无人机派单系统 · 在线库迁移：新增 apply_draft（H5 申请单草稿）
-- 库：drone_dispatch    MySQL 8.4
--
-- 背景（详见根 docs/申请草稿接口-后端补齐说明.md）：
--   申请单草稿此前只存 H5 的 sessionStorage，换设备 / 清缓存即丢。现改为登录用户
--   每次改动把整份草稿存服务端，换设备登录后拉回来续填。接口契约：
--     PUT/GET/DELETE /api/h5/apply-draft（登录，见 H5ApplyDraftController）
--
-- 语义：
--   payload 是 JSON 文本，不是关系列 —— 草稿是申请单全量状态的镜像（场地、规模、
--     判定单、报价快照、确认留痕……）。结构随 H5 页面迭代演进、每次改动整份覆盖；
--     拆成关系列等于在服务端复刻前端状态机，H5 加一步后端就要改表。
--     服务端职责只有「原样存取」：不解读、不校验语义，只挡空值与超长。
--   一个人一行（uk_apply_draft_user）—— 新 PUT 整份替换、不做字段合并。
--   无软删 —— 草稿不是业务留痕，DELETE 即物理删除（用户主动放弃时触发）。
--
-- 幂等性（本脚本可重复执行）：
--   本地库里可能已存在一张 apply_draft —— 早前那次「AI 动后端」的实现被撤销时只回滚了
--   Java 代码，表留在了库里（实测：缺 created_at，updated_at 是 datetime 非 datetime(3)）。
--   而 CREATE TABLE IF NOT EXISTS 对已存在的表<b>什么都不做</b>，直接照脚本建表会留下一个
--   与 schema.sql 不一致的空壳。所以这里分三段：
--     ① 表不存在 → 按 schema.sql 建全
--     ② 表存在但缺 created_at → 补列（存量行按补列时刻填，该列不参与业务逻辑）
--     ③ 表存在但 updated_at 精度不是 3 → 统一到 DATETIME(3)（DATETIME→DATETIME(3) 不丢值）
--   判断靠 information_schema + PREPARE 动态 SQL（MySQL 不支持 ADD COLUMN IF NOT EXISTS）。
--
-- 执行（app 账号对本库有 ALL PRIVILEGES，可 DDL）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-apply-draft.sql
-- ============================================================

SET NAMES utf8mb4;

-- ① 全新库：一次建全
CREATE TABLE IF NOT EXISTS apply_draft (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL COMMENT '所属用户 → users.id',
    payload    MEDIUMTEXT  NOT NULL COMMENT '草稿 JSON（申请单全量状态，含价目快照），服务端原样存取',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_apply_draft_user (user_id),
    CONSTRAINT fk_apply_draft_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='H5 申请单草稿（每用户一份，登录后跨设备恢复）';

-- ② 旧表补 created_at（已存在则跳过）
SET @has_created_at := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apply_draft' AND COLUMN_NAME = 'created_at');
SET @ddl := IF(@has_created_at = 0,
    'ALTER TABLE apply_draft ADD COLUMN created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) AFTER payload',
    'SELECT ''apply_draft.created_at 已存在，跳过''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ③ 旧表 updated_at 精度归一到 DATETIME(3)（已是 3 则跳过）
SET @upd_precision := (
    SELECT DATETIME_PRECISION FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apply_draft' AND COLUMN_NAME = 'updated_at');
SET @ddl := IF(@upd_precision IS NOT NULL AND @upd_precision <> 3,
    'ALTER TABLE apply_draft MODIFY COLUMN updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)',
    'SELECT ''apply_draft.updated_at 精度已为 3，跳过''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 核对：应为 1 表 / 5 列 / 1 唯一键 uk_apply_draft_user / 1 外键 fk_apply_draft_user
-- SELECT COUNT(*) AS cols FROM information_schema.COLUMNS
--   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'apply_draft';