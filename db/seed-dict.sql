-- ============================================================
-- 无人机派单系统 · 字典种子数据（收窄后：仅系统级纯枚举）
-- 库：drone_dispatch
--
-- 配置四域重构（对齐原型 v7）后的字典定位：
--   字典只放「不带价格、纯文案」的系统级枚举；带价格 / 影响下单金额的规则
--   （架次/时长/附加/图案/退款）已迁至 pricing_rule（见 seed-pricing.sql），
--   演出时段 time_slot 已被档期自由配置取代而停用清理。
--   本文件当前含 4 个内置枚举类型：order_status、venue_city、venue_airspace、venue_permit。
--   场地三个枚举随场地档案扩展一起加入（迁移脚本见 db/alter-venue-dict.sql）。
--
-- 可重复执行：sys_dict 靠 uk_dict_code、sys_dict_item 靠 uk(dict_code,item_key)
--   用 INSERT IGNORE 去重，重复跑不报错、不覆盖人工修改。
--
-- 前置：先执行 schema.sql 建好 sys_dict / sys_dict_item 两表。
-- 执行（应用业务账号 app 即可，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/seed-dict.sql
-- ============================================================

SET NAMES utf8mb4;

-- ───────────────────────── 字典类型（纯枚举，当前 4 行）─────────────────────────

-- sort 决定类型在管理端列表中的顺序（升序）；新增自定义枚举类型由服务端取 max(sort)+1 排到末尾。
-- system_flag=1：order_status 是系统级枚举，被订单/看板/状态标签引用，必须禁止删除
--   （deleteType 只保护 flag=1 的类型；标成 0 会让一次误删级联清空 9 个订单状态）。
-- 场地三个枚举同样是系统级：场地档案的 city / airspace / permit 三列引用它们，
--   前端引擎按字符串常量判断，删掉整类会让档案里的存量值失去解释。
-- 存量库用 db/alter-dict-order-status-system-flag.sql 修正 order_status 的 flag，
--   场地三枚举用 db/alter-venue-dict.sql 增量补。
INSERT IGNORE INTO sys_dict (dict_code, dict_name, system_flag, remark, sort) VALUES
    ('order_status', '订单状态', 1, '订单生命周期状态枚举（系统级下拉，不带价格；可按业务扩展）', 1),
    ('venue_city',     '场地城市',     1, '场地所在城市编码（H5 按城市查政策/审批/真高上限/天气），值需与原型 policy.js 的 CITIES 一致', 2),
    ('venue_airspace', '场地空域性质', 1, 'FIT 适飞空域 / CONTROLLED 管制空域；决定审批周期档、报价与判定结论', 3),
    ('venue_permit',   '场地许可状态', 1, '场地管理方同意证明的办理状态；判定单「场地许可」一条据此出 PASS/WARN/FAIL', 4),
    ('venue_source_type', '场地档案来源', 1, '这条档案数据的来源类型；决定该不该拿它出确定结论（POI/策略估算不算实测）', 5);

-- ─────────────────────── 订单状态 order_status ────────────────────

INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('order_status', 'PENDING_PAY',    '待支付', 0.0000, '', 1, 1),
    ('order_status', 'PENDING_ACCEPT', '待接单', 0.0000, '', 2, 1),
    ('order_status', 'ACCEPTED',       '已接单', 0.0000, '', 3, 1),
    ('order_status', 'IN_SERVICE',     '执行中', 0.0000, '', 4, 1),
    ('order_status', 'COMPLETED',      '已完成', 0.0000, '', 5, 1),
    ('order_status', 'REVIEWED',       '已评价', 0.0000, '', 6, 1),
    ('order_status', 'CANCELLED',      '已取消', 0.0000, '', 7, 1),
    ('order_status', 'REFUNDING',      '退款中', 0.0000, '', 8, 1),
    ('order_status', 'REFUNDED',       '已退款', 0.0000, '', 9, 1);

-- ─────────────────────── 场地城市 venue_city ───────────────────────
-- item_key 是 H5 引擎使用的城市编码（大写两字母），item_label 是展示名。
-- 顺序对齐原型 CITIES 的声明顺序（昆明 → 保山 → 临沧 → 曲靖 → 玉溪 → 大理 → 丽江 → 西双版纳）。
-- 注意：H5 场地对接文档只列了 6 个城市，原型实际有 8 个（多 QJ 曲靖、YX 玉溪），这里按原型灌全。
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
-- 与其它枚举的差别：它不参与判定，只回答「这份档案凭什么算数」。
-- 判据：只有 SURVEY（实测）与 OFFLINE_PERMIT（线下许可文件）能支撑出确定结论；
--   POI / GOV_DOC / STRATEGY 拿到的是点位或政策，不是场地物理条件。
INSERT IGNORE INTO sys_dict_item (dict_code, item_key, item_label, item_value, extra, sort, status) VALUES
    ('venue_source_type', 'SURVEY',         '现场实测',     0.0000, '实测物理条件，可支撑容量与判定结论', 1, 1),
    ('venue_source_type', 'GOV_DOC',        '政府公告',     0.0000, '适飞空域/净空保护区等政府公告，需录文号与生效日', 2, 1),
    ('venue_source_type', 'OFFLINE_PERMIT', '线下许可文件', 0.0000, '管理方同意证明、评估报告等线下文件', 3, 1),
    ('venue_source_type', 'POI',            '地图兴趣点',   0.0000, '仅点位来自地图，物理条件未知', 4, 1),
    ('venue_source_type', 'STRATEGY',       '策略估算',     0.0000, '按区域策略推算，未实测，不得出确定结论', 5, 1);
