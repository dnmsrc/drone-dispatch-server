-- ============================================================
-- 无人机派单系统 · 存量库迁移：venue_airspace 枚举统一为大写
-- 库：drone_dispatch
--
-- 背景：本批新增的 venue_airspace 沿用原型的小写 fit / controlled，与同批的
--   venue_permit（GRANTED）与 venue_city（KM）大小写混用。按 docs/枚举与编码规范.md
--   统一为全大写 → FIT / CONTROLLED。
--
-- 影响面（四处必须同时改，缺一即静默错误）：
--   1) 字典 sys_dict_item.item_key
--   2) 存量场地数据 venues.airspace
--   3) 服务端白名单 VenueCodes.AIRSPACES（已随代码提交）
--   4) H5 适配层：原型引擎硬编码 === 'fit'，必须把 FIT 映射回 fit，
--      否则适飞空域判成"预警"、管制空域不加 8000 审批费
--
-- 幂等：条件锁死旧值，重复执行无副作用。
-- 若报 Duplicate entry（库里同时存在 fit 与 FIT 两行），说明有人手工插过新值，
--   先人工合并两行再重跑本脚本 —— 不要靠 REPLACE 掩盖。
--
-- 前置：先执行完 db/alter-venue-dict.sql（字典三类型已存在）。
-- 执行（app 账号，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-venue-airspace-uppercase.sql
-- ============================================================

SET NAMES utf8mb4;

-- 1. 字典值
UPDATE sys_dict_item SET item_key = 'FIT'
 WHERE dict_code = 'venue_airspace' AND item_key = 'fit';

UPDATE sys_dict_item SET item_key = 'CONTROLLED'
 WHERE dict_code = 'venue_airspace' AND item_key = 'controlled';

-- 2. 字典类型备注（原文写着 fit / controlled）
UPDATE sys_dict SET remark = 'FIT 适飞空域 / CONTROLLED 管制空域；决定审批周期档、报价与判定结论'
 WHERE dict_code = 'venue_airspace';

-- 3. 存量场地数据（含已软删行：将来恢复删除也需要能解释）
UPDATE venues SET airspace = 'FIT'
 WHERE airspace = 'fit';

UPDATE venues SET airspace = 'CONTROLLED'
 WHERE airspace = 'controlled';

-- 4. 核对：应全是大写，且没有残留小写
SELECT 'dict' AS src, item_key, item_label FROM sys_dict_item
 WHERE dict_code = 'venue_airspace';

SELECT 'venues' AS src, airspace, COUNT(*) AS cnt FROM venues
 WHERE airspace IS NOT NULL GROUP BY airspace;

-- 应为 0 行
SELECT 'REMAIN_LOWERCASE' AS chk, dict_code, item_key FROM sys_dict_item
 WHERE dict_code = 'venue_airspace' AND BINARY item_key <> UPPER(item_key)
UNION ALL
SELECT 'REMAIN_LOWERCASE', 'venues', airspace FROM venues
 WHERE airspace IS NOT NULL AND BINARY airspace <> UPPER(airspace);