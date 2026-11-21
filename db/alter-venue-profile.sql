-- ============================================================
-- 无人机派单系统 · 在线库迁移：venues 从「点位」扩到「场地档案」
-- 库：drone_dispatch    MySQL 8.4
--
-- 背景（详见 交付/drone-dispatch-h5/场地对接缺省项.md 与 H5 引擎实现）：
--   H5 的容量判定 / 合规判定 / 报价 / 日历四个引擎都读场地档案，
--   而库里原来只有 name / address / lng / lat 四个业务列：
--     · 容量：launch_area_m2 / max_drones_cap → 这个场地最多能飞几架（决定可选档位）
--     · 合规：airspace / height_m / clear_radius_m / edge_ratio / projection_margin_m /
--             circle_ok / permit / official_eval_done / uses_specific_frequency /
--             emc_complex / border / border_distance_km / airport_zone / crowd → 判定单逐条结论
--     · 报价：上述 + distance_to_city_km / power
--     · 日历：city / virtual / daily_capacity / slot_capacity
--   少一个 city 或 airspace，报价与判定就是错的，因此一次补齐，不做「半接」。
--
-- 字段依据：以原型 H5 引擎实际读取的字段为准（drone-dispatch-prototype/h5/src/engine/
--   venues.js、judge.js、judgeFee.js、pricing.js、calendar.js、consult.js 的并集），
--   不按文档清单机械照抄 —— 文档正文写「21 列」，但其三张分表实际列出 23 个字段，
--   这里按代码实测的 23 列实现（明细见 docs/场地档案字段与接口-交付说明.md 的冲突点第 1 条）。
--
-- 可空性口径：新产品必须先建场地再补实测数据，所以 23 列全部可空或有保守默认值，
--   由 virtual（是否已实测）区分两种状态：
--     virtual = 1（默认，未实测）→ 物理条件可空，H5 只给「预判定 · 待实地勘察」，不出容量
--     virtual = 0（已实测）      → Service 强制校验物理条件齐全，否则 400，防止「标了实测却是空档案」
--   这一点与原型有差异（原型新建场地没有 virtual 字段、按 false 处理，会出现容量算成 0 的错算），
--   差异已记录在交付说明的冲突点第 4 条。
--
-- 列名一处注意：档案状态列在库里叫 is_virtual 而不是 virtual —— VIRTUAL 是 MySQL 的
--   关键字（生成列修饰符），ADD COLUMN virtual TINYINT 会被解析成生成列而 1064。
--   Java 实体与 H5 出参仍用 virtual，映射在 VenueRepository 一处收口。
--
-- 幂等性：MySQL 8 的 ALTER TABLE 不支持 ADD COLUMN IF NOT EXISTS，本脚本只执行一次；
--   重复执行会报 Duplicate column name，属预期（说明已迁移过）。
--   db/schema.sql 的 venues 建表已同步包含这 23 列，新环境直接建表即可，不需要跑本脚本。
--
-- 执行（app 账号对本库有 ALL PRIVILEGES，可 DDL）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/alter-venue-profile.sql
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE venues
    -- ── 基础与空域 ──
    ADD COLUMN city VARCHAR(8) NULL
        COMMENT '所在城市编码，取值见字典 venue_city（KM/DL/LJ/BS/BN/LC/QJ/YX）'
        AFTER lat,
    ADD COLUMN airspace VARCHAR(16) NULL
        COMMENT '空域性质：FIT 适飞 / CONTROLLED 管制（字典 venue_airspace）'
        AFTER city,
    -- ── 物理条件（实测；决定最多能飞几架）──
    ADD COLUMN height_m INT NULL
        COMMENT '表演真高（m），与城市 ceilingM 对比决定是否转管制报批'
        AFTER airspace,
    ADD COLUMN clear_radius_m INT NULL
        COMMENT '实测净空中心半径（m），团体标准要求 ≥ 500'
        AFTER height_m,
    ADD COLUMN edge_ratio DECIMAL(4,2) NULL
        COMMENT '边缘水平距离 / 飞行高度（倍），团体标准要求 ≥ 1.5'
        AFTER clear_radius_m,
    ADD COLUMN launch_area_m2 INT NULL
        COMMENT '起降区面积（m²），要求 ≥ 2 × 集群展开面积'
        AFTER edge_ratio,
    ADD COLUMN projection_margin_m INT NULL
        COMMENT '画面垂直投射地面边界外延（m），武汉规范要求 ≥ 30'
        AFTER launch_area_m2,
    ADD COLUMN circle_ok TINYINT NOT NULL DEFAULT 0
        COMMENT '圈层防护是否落实：1 落实 / 0 需补建'
        AFTER projection_margin_m,
    ADD COLUMN crowd INT NULL
        COMMENT '场地默认观众规模（人），未填观众数时兜底'
        AFTER circle_ok,
    ADD COLUMN power VARCHAR(64) NULL
        COMMENT '供电条件，如「市电（380V/60A）」「发电机（需自备）」'
        AFTER crowd,
    ADD COLUMN distance_to_city_km DECIMAL(6,1) NULL
        COMMENT '距市区（km），报价后勤档：> 30 / > 10 分档'
        AFTER power,
    -- ── 容量与档期 ──
    ADD COLUMN daily_capacity INT NULL
        COMMENT '该场地每日可接单数（日历容量）'
        AFTER distance_to_city_km,
    ADD COLUMN slot_capacity INT NULL
        COMMENT '该场地单时段容量（日历容量）'
        AFTER daily_capacity,
    ADD COLUMN max_drones_cap INT NULL
        COMMENT '场地硬上限（架），与面积算出的上限取小'
        AFTER slot_capacity,
    -- ── 合规档案（判定单逐条结论）──
    ADD COLUMN permit VARCHAR(16) NULL
        COMMENT '场地管理方许可：GRANTED 已取得 / PENDING 办理中 / NONE 未取得（字典 venue_permit）'
        AFTER max_drones_cap,
    ADD COLUMN official_eval_done TINYINT NOT NULL DEFAULT 0
        COMMENT '是否已做过初次活动可行性评估：1 已做（二次活动不重做）/ 0 未做'
        AFTER permit,
    ADD COLUMN uses_specific_frequency TINYINT NOT NULL DEFAULT 0
        COMMENT '是否使用型号核准的特定频率：1 是（免频率许可）/ 0 否'
        AFTER official_eval_done,
    ADD COLUMN emc_complex TINYINT NOT NULL DEFAULT 0
        COMMENT '电磁环境是否复杂：1 复杂（判定不通过）/ 0 无强干扰源'
        AFTER uses_specific_frequency,
    ADD COLUMN border TINYINT NOT NULL DEFAULT 0
        COMMENT '是否边境地区：1 是（涉边境管制空域）'
        AFTER emc_complex,
    ADD COLUMN border_distance_km INT NULL
        COMMENT '距国（边）境距离（km），配合 border 出条款'
        AFTER border,
    ADD COLUMN airport_zone TINYINT NOT NULL DEFAULT 0
        COMMENT '是否机场净空保护区：1 是（判定预警 + 判定费 +600）'
        AFTER border_distance_km,
    -- ── 展示 ──
    ADD COLUMN is_virtual TINYINT NOT NULL DEFAULT 1
        COMMENT '未实测场地标记：1 未实测（只给预判定 + 待实地勘察，不出容量）/ 0 已实测。新建场地默认 1'
        AFTER airport_zone,
    ADD COLUMN note VARCHAR(255) NULL
        COMMENT '场地档案备注（合规依据、实测结论）'
        AFTER is_virtual;

-- 核对：应看到 23 个新列，且 is_virtual 的默认值为 1
SHOW COLUMNS FROM venues;