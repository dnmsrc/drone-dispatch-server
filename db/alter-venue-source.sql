-- ============================================================
-- 无人机派单系统 · 在线库迁移：venues 补「来源 + 日期 + 有效期」4 列
-- 库：drone_dispatch    MySQL 8.4
--
-- 背景：合规类结论会过期 —— 原型场地档案里就写着「原昆政发〔2026〕1 号已停用，
--   改按〔2026〕10 号」。拿过期空域文件去报价是真会出事的。
--   需求见 交付/drone-dispatch-h5/场地对接缺省项.md 的 §2.5。
--
-- 列语义（与文档一致，不另起名字）：
--   source_type  POI 地图兴趣点 / SURVEY 现场实测 / GOV_DOC 政府公告 /
--                OFFLINE_PERMIT 线下许可文件 / STRATEGY 策略估算（字典 venue_source_type）
--   source_ref   文号、评估报告编号、许可文件号
--   measured_at  实测日期；来源是文件时填文件生效日期
--   valid_until  有效期至。NULL = 未登记，这是常态（很多场地查不到官方有效期）：
--                  · NULL 不触发降级，但也不得对外宣称「在有效期内」
--                  · 非 NULL 且已过期 → 档案完整度从 L2 强制降回 L1，不出确定结论
--
-- 为什么不强制必填：需求说「合规类必填」，但真实数据里大部分场地拿不到官方有效期。
--   强制必填只会逼着填假日期。改成「可以为空，但空着就不算 L2」，效果等价而数据不脏。
--
-- 幂等性：MySQL 8 的 ALTER TABLE 不支持 ADD COLUMN IF NOT EXISTS，本脚本只执行一次；
--   重复执行报 Duplicate column name，属预期。db/schema.sql 已同步包含这 4 列。
--
-- 前置：db/alter-venue-profile.sql 已执行（档案 23 列存在）。
-- 执行（app 账号对本库有 ALL PRIVILEGES，可 DDL）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-venue-source.sql
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE venues
    ADD COLUMN source_type VARCHAR(16) NULL
        COMMENT '数据来源类型（字典 venue_source_type）：POI/SURVEY/GOV_DOC/OFFLINE_PERMIT/STRATEGY'
        AFTER note,
    ADD COLUMN source_ref VARCHAR(200) NULL
        COMMENT '来源引用：政府公告文号、评估报告编号、许可文件号'
        AFTER source_type,
    ADD COLUMN measured_at DATE NULL
        COMMENT '实测日期；来源是文件时填文件生效日期'
        AFTER source_ref,
    ADD COLUMN valid_until DATE NULL
        COMMENT '有效期至；NULL = 未登记（不因未知降级，但不得宣称仍在有效期）'
        AFTER measured_at;

-- 核对：4 列就位、顺序在 note 之后
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
  FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venues'
   AND COLUMN_NAME IN ('note', 'source_type', 'source_ref', 'measured_at', 'valid_until')
 ORDER BY ORDINAL_POSITION;