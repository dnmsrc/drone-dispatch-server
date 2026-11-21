-- ============================================================
-- 无人机派单系统 · 在线库迁移：新增场地档案枚举字典（venue_city / venue_airspace / venue_permit / venue_source_type）
-- 库：drone_dispatch
--
-- 背景：场地档案里的 city / airspace / permit 是「前端引擎按字符串常量判断」的值，
--   不能存自由文本 —— 存错一个字母，报价与判定就静默走错分支且不报错。
--   因此三个枚举进 sys_dict（system_flag=1 内置），管理端下拉直接由字典驱动，
--   H5 引擎按固定值比较。
--
-- 与文档的差异（见 docs/场地档案字段与接口-交付说明.md 冲突点第 2 条）：
--   H5 场地对接文档只列了 KM/DL/LJ/BS/BN/LC 六个城市，而原型 policy.js 的 CITIES
--   实际有 8 个（多出 QJ 曲靖、YX 玉溪，两者都有完整的政策与审批档期数据）。
--   这里按原型灌 8 个：字典少两个城市，将来在曲靖/玉溪建场地就录不进去。
--
-- 幂等：sys_dict 靠 uk_dict_code、sys_dict_item 靠 uk(dict_code,item_key) 去重，
--   用 INSERT IGNORE 重复执行不报错、不覆盖人工修改。
--   注意：INSERT IGNORE 也不会把「被人工停用」的条目重新启用，这是预期的。
--
-- 前置：已执行 schema.sql（sys_dict / sys_dict_item 两表）。
-- 执行（app 账号，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-venue-dict.sql
-- ============================================================

SET NAMES utf8mb4;

-- ───────────────────────── 字典类型（4 行）─────────────────────────

-- 场地相关枚举被场地档案的 city / airspace / permit / source_type 四列引用，
-- 与 order_status 一样属于系统级枚举：管理端可以增改条目，但不允许删整类。
INSERT IGNORE INTO sys_dict (dict_code, dict_name, system_flag, remark, sort) VALUES
    ('venue_city',     '场地城市',     1, '场地所在城市编码（H5 按城市查政策/审批/真高上限/天气），值需与原型 policy.js 的 CITIES 一致', 2),
    ('venue_airspace', '场地空域性质', 1, 'FIT 适飞空域 / CONTROLLED 管制空域；决定审批周期档、报价与判定结论', 3),
    ('venue_permit',   '场地许可状态', 1, '场地管理方同意证明的办理状态；判定单「场地许可」一条据此出 PASS/WARN/FAIL', 4),
    ('venue_source_type', '场地档案来源', 1, '这条档案数据的来源类型；决定该不该拿它出确定结论（POI/策略估算不算实测）', 5);

-- ─────────────────────── 场地城市 venue_city ───────────────────────
-- item_key 是 H5 引擎使用的城市编码（大写两字母），item_label 是展示名。
-- 顺序对齐原型 CITIES 的声明顺序（昆明 → 保山 → 临沧 → 曲靖 → 玉溪 → 大理 → 丽江 → 西双版纳）。
INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('venue_city', 'KM', '昆明',       0.0000, '昆明市人民政府 · 昆政发〔2026〕10 号', 1, 1),
    ('venue_city', 'BS', '保山',       0.0000, '保山市适飞空域范围通告（2025-12-25）', 2, 1),
    ('venue_city', 'LC', '临沧',       0.0000, '临沧市适飞空域范围通告（已重新公布，待核实文号）', 3, 1),
    ('venue_city', 'QJ', '曲靖',       0.0000, '曲靖市适飞空域（文号待核实）', 4, 1),
    ('venue_city', 'YX', '玉溪',       0.0000, '玉溪市适飞空域（文号待核实）', 5, 1),
    ('venue_city', 'DL', '大理',       0.0000, '大理州适飞空域（文号待核实）', 6, 1),
    ('venue_city', 'LJ', '丽江',       0.0000, '丽江市适飞空域（文号待核实）', 7, 1),
    ('venue_city', 'BN', '西双版纳',   0.0000, '西双版纳州适飞空域（文号待核实）', 8, 1);

-- ────────────────────── 场地空域性质 venue_airspace ──────────────────────
INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('venue_airspace', 'FIT',        '适飞空域', 0.0000, '落在市级以上政府公布的适飞空域内，真高上限按城市 ceilingM', 1, 1),
    ('venue_airspace', 'CONTROLLED', '管制空域', 0.0000, '不在适飞空域内，须按管制空域申请（审批周期取 large 档）', 2, 1);

-- ────────────────────── 场地许可状态 venue_permit ──────────────────────
INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('venue_permit', 'GRANTED', '已取得同意证明', 0.0000, '已取得场地管理方书面同意（备案内容第七项）', 1, 1),
    ('venue_permit', 'PENDING', '办理中',         0.0000, '同意证明办理中，判定单出预警', 2, 1),
    ('venue_permit', 'NONE',    '未取得',         0.0000, '未取得同意证明，判定单不通过，需甲方协调或改场地', 3, 1);

-- ────────────────────── 档案数据来源 venue_source_type ──────────────────────
-- 与其它三个枚举的差别：它不参与判定，只回答「这份档案凭什么算数」。
-- 只有 SURVEY（实测）与 OFFLINE_PERMIT（线下许可文件）能支撑出确定结论；
--   POI / GOV_DOC / STRATEGY 拿到的是点位或政策，不是场地物理条件。
INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('venue_source_type', 'SURVEY',         '现场实测',     0.0000, '实测物理条件，可支撑容量与判定结论', 1, 1),
    ('venue_source_type', 'GOV_DOC',        '政府公告',     0.0000, '适飞空域/净空保护区等政府公告，需录文号与生效日', 2, 1),
    ('venue_source_type', 'OFFLINE_PERMIT', '线下许可文件', 0.0000, '管理方同意证明、评估报告等线下文件', 3, 1),
    ('venue_source_type', 'POI',            '地图兴趣点',   0.0000, '仅点位来自地图，物理条件未知', 4, 1),
    ('venue_source_type', 'STRATEGY',       '策略估算',     0.0000, '按区域策略推算，未实测，不得出确定结论', 5, 1);

-- 核对：应见 4 个类型、18 个条目
SELECT dict_code, COUNT(*) AS item_cnt FROM sys_dict_item
 WHERE dict_code IN ('venue_city', 'venue_airspace', 'venue_permit', 'venue_source_type')
 GROUP BY dict_code ORDER BY dict_code;