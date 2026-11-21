-- ============================================================
-- 无人机派单系统 · 场地档案种子（云南 6 个预设场地；丽江因政策原件未查到暂不灌）
-- 库：drone_dispatch
--
-- 数据来源：原型 H5 引擎 drone-dispatch-prototype/h5/src/engine/venues.js 的 VENUES
--   （H5 仓 drone-dispatch-h5/src/mock/engines/venues.js 为同一份数据的转写）。
--   字段一一对应，不做「演示简化」：报价 / 合规判定 / 容量 / 日历四个引擎都吃这套数。
--
-- 与原型的两处刻意差异（见 docs/场地档案字段与接口-交付说明.md 冲突点第 3、5 条）：
--   1) airport_zone：原型 VENUES 没有这个字段，但 judge.js / judgeFee.js / consult.js 都读它
--      （原型里恒为 undefined → 永远判「不在净空区」，与 V01/V06 的 note「机场净空外围」矛盾）。
--      这里按 note 回填：V01、V06 = 1，其余 = 0；属推断值，需业务方复核。
--   2) virtual：原型 7 条均未设置该键（falsy），这里显式写 0 = 已实测，语义与原型一致。
--
-- 来源与时效（source_type / source_ref / measured_at / valid_until）：
--   2026-11 按官方公开文件逐条核对，只填能引到原文的：
--     昆明  昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）
--     大理  大政发〔2026〕2号（2026-02-09 公布并实施）
--     保山  2025-12-25 通告（未标文号）
--     临沧  2026-05-18 通告（未标文号，优化调整版）
--     版纳  2026-05-13 通告（2026-05-14 零时启用，未标文号）
--     丽江  市政府确曾公布，但通告原件未检索到 → 四个字段一律 NULL，不做推测
--   所有市级文件都没有「有效期」条款，valid_until 因此全部为 NULL ——
--   这不是漏填，是文件本身没写；填「长期有效」属于编造。
--
--   ⚠ 时效风险：云南省 2026-05-14 零时启用新版适飞空域并停用原版。保山（2025-12-25）、
--   大理（2026-02-09）发布在旧版时期，截至核对时未见更新版通告，实际应以 UOM 平台图层为准。
--   档案里已写入该提示，不要把「有文号」误解成「现行有效」。
--
--   ⚠ 物理条件的诚实边界：这 6 条的面积 / 净空 / 真高 / 边距取自原型演示数据，
--   **不是现场实测**，但 is_virtual 仍为 0（与原型一致，演示需要它们能出确定结论）。
--   source_type 因此统一填 GOV_DOC（政策依据有原文可引），不是 SURVEY ——
--   别让这个字段看起来像「已实地测量」，那会误导后续报价与判定。
--
-- 幂等：按 name 去重（同名未删除场地视为已存在），重复执行不插入、不覆盖人工修改。
--   注意 venues 没有业务唯一键，故用 NOT EXISTS 判重；改名后再跑会插成新行。
--
-- 前置：先执行 db/schema.sql，再执行 db/alter-venue-profile.sql（存量库）。
-- 不建议在已有真实场地档案的库上执行本脚本 —— 它是演示种子，不是数据迁移。
--
-- 执行（app 账号，仅 DML）：
--   mysql -uapp -p --default-character-set=utf8mb4 drone_dispatch < db/seed-venues.sql
-- ============================================================

SET NAMES utf8mb4;

-- 用临时表承载种子值，再按 name 判重插入：6 条逐条写 INSERT ... SELECT 会重复 27 个列名 6 次。
-- CREATE TEMPORARY TABLE ... LIKE 只复制结构（含 id 自增），列名与正式表天然一致，
-- 将来 venues 再加列时本脚本不会因为列清单不同步而写丢。
DROP TEMPORARY TABLE IF EXISTS seed_venues;
CREATE TEMPORARY TABLE seed_venues LIKE venues;

INSERT INTO seed_venues
    (name, address, lng, lat, enabled, deleted,
     city, airspace, height_m, clear_radius_m, edge_ratio, launch_area_m2, projection_margin_m,
     circle_ok, crowd, power, distance_to_city_km, daily_capacity, slot_capacity, max_drones_cap,
     permit, official_eval_done, uses_specific_frequency, emc_complex, border, border_distance_km,
     airport_zone, is_virtual, note, source_type, source_ref, measured_at, valid_until)
VALUES
    ('滇池国际会展中心广场', '昆明市 · 滇池路 148 号', 102.685100, 24.961200, 1, 0,
     'KM', 'CONTROLLED', 150, 520, 1.60, 9200, 34,
     1, 1500, '市电（380V/60A）', 6.0, 2, 1, 1000,
     'GRANTED', 1, 1, 0, 0, NULL,
     1, 0,
     '机场净空外围，属管制空域；管理方已出具同意证明；初次活动前已由公安机关会同空管、气象、无线电管理等部门完成可行性评估',
     'GOV_DOC', '昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）', '2026-06-15', NULL),
    ('海埂大坝观景平台', '昆明市 · 滇池路海埂大坝', 102.661200, 24.940500, 1, 0,
     'KM', 'FIT', 110, 600, 1.80, 6400, 30,
     1, 800, '市电（380V/40A）', 12.0, 2, 1, 400,
     'GRANTED', 1, 1, 0, 0, NULL,
     0, 0,
     '落入昆明市适飞空域（昆政发〔2026〕10 号，2026-06-15 落款；原昆政发〔2026〕1 号已同步停用）',
     'GOV_DOC', '昆政发〔2026〕10号（2026-06-15 落款，替代昆政发〔2026〕1号）', '2026-06-15', NULL),
    ('洱海生态公园东岸草坪', '大理市 · 洱海生态廊道才村段', 100.193500, 25.704200, 1, 0,
     'DL', 'FIT', 120, 480, 1.40, 7800, 30,
     0, 1200, '发电机（需自备）', 18.0, 1, 1, 500,
     'PENDING', 0, 1, 1, 0, NULL,
     0, 0,
     '净空中心半径不足 500 m（东侧有 10 kV 线路，属强电磁干扰源）；圈层防护缓冲区未达 20 m；初次活动前可行性评估未做',
     'GOV_DOC', '大政发〔2026〕2号（2026-02-09 公布并实施；省级新版空域 2026-05-14 启用，未见大理更新版）', '2026-02-09', NULL),
    /* 丽江：政策原件未检索到，暂不灌（保留原文待补，补到后去掉本注释即可）
    ('丽江古城四方街', '丽江市 · 古城区四方街', 100.234500, 26.871200, 1, 0,
     'LJ', 'CONTROLLED', 90, 260, 1.10, 2600, 22,
     0, 3000, '市电（220V/30A）', 1.0, 1, 1, 150,
     'NONE', 0, 0, 0, 0, NULL,
     0, 0,
     '四周建筑包围、净空半径严重不足；观众密度高，触发「飞越集会人群上空」例外；未使用国家确定的特定频率，需无线电频率使用许可和电台执照。政策依据待补：丽江市政府确曾公布适飞空域，但通告原件未检索到，故本行 source_* 留空，不做推测',
     NULL, NULL, NULL, NULL),
    */
    ('施甸县城中心广场', '保山市 · 施甸县姚关镇', 99.391200, 24.721500, 1, 0,
     'BS', 'FIT', 120, 560, 1.70, 5200, 30,
     1, 600, '市电（380V/40A）', 45.0, 1, 1, 300,
     'GRANTED', 0, 1, 0, 1, 38,
     0, 0,
     '边境地区：需取得有权的空中交通管理机构批准（云南草案第二十五条）；国界线我方一侧 25000 m 内航测航摄需省人民政府同意。适用保山市 2025-12-25 公布的适飞空域；省级新版空域已于 2026-05-14 启用，未见保山更新版，实际以 UOM 图层为准',
     'GOV_DOC', '保山市适飞空域范围通告（2025-12-25 落款，无文号）', '2025-12-25', NULL),
    ('告庄西双景大金塔广场', '景洪市 · 告庄西双景', 100.801200, 22.013500, 1, 0,
     'BN', 'CONTROLLED', 130, 510, 1.50, 6800, 32,
     1, 2200, '市电（380V/60A）', 4.0, 2, 1, 600,
     'GRANTED', 1, 1, 0, 1, 62,
     1, 0,
     '边境地区 + 机场净空外围；夜间灯光条件好（夜间或低能见度须开启灯光系统并保持良好状态，条例第三十二条第七项）',
     'GOV_DOC', '西双版纳州适飞空域范围通告（2026-05-13 发布，2026-05-14 零时启用，无文号）', '2026-05-13', NULL),
    ('临翔区市民广场', '临沧市 · 临翔区文华路', 100.085600, 23.889500, 1, 0,
     'LC', 'FIT', 115, 540, 1.60, 4600, 30,
     1, 500, '市电（380V/40A）', 3.0, 1, 1, 250,
     'GRANTED', 1, 1, 0, 1, 75,
     0, 0,
     '边境地区需取得有权空管机构批准；场地实测数据完整，可承接 250 架以内',
     'GOV_DOC', '临沧市适飞空域范围通告（2026-05-18 落款，无文号；系优化调整版）', '2026-05-18', NULL);

-- 只插入库里还没有的（同名未删除视为已存在）
INSERT INTO venues
    (name, address, lng, lat, enabled, deleted,
     city, airspace, height_m, clear_radius_m, edge_ratio, launch_area_m2, projection_margin_m,
     circle_ok, crowd, power, distance_to_city_km, daily_capacity, slot_capacity, max_drones_cap,
     permit, official_eval_done, uses_specific_frequency, emc_complex, border, border_distance_km,
     airport_zone, is_virtual, note, source_type, source_ref, measured_at, valid_until)
SELECT
     s.name, s.address, s.lng, s.lat, s.enabled, s.deleted,
     s.city, s.airspace, s.height_m, s.clear_radius_m, s.edge_ratio, s.launch_area_m2, s.projection_margin_m,
     s.circle_ok, s.crowd, s.power, s.distance_to_city_km, s.daily_capacity, s.slot_capacity, s.max_drones_cap,
     s.permit, s.official_eval_done, s.uses_specific_frequency, s.emc_complex, s.border, s.border_distance_km,
     s.airport_zone, s.is_virtual, s.note,
     s.source_type, s.source_ref, s.measured_at, s.valid_until
  FROM seed_venues s
 WHERE NOT EXISTS (
           SELECT 1 FROM venues v WHERE v.name = s.name AND v.deleted = 0
       );

DROP TEMPORARY TABLE IF EXISTS seed_venues;

-- 核对：应见 6 条云南档案（city 非空、is_virtual = 0），且原有的其它场地不受影响
SELECT id, city, name, airspace, permit, launch_area_m2, max_drones_cap, is_virtual
  FROM venues
 WHERE city IS NOT NULL AND deleted = 0
 ORDER BY id;

-- 提示：库里若还留着「杭州」联调场地（address LIKE '杭州市%'），H5 会出现
--   「杭州场地 + 云南政策」的混搭。清理属业务决策，本脚本不自动执行，需要时手工跑：
--     UPDATE venues SET deleted = 1, deleted_at = NOW(3)
--      WHERE address LIKE '杭州市%' AND deleted = 0;