package com.skyshow.dispatch.repository;

import com.skyshow.dispatch.entity.Venue;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import org.springframework.jdbc.core.RowMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** venues 表数据访问：只写 SQL 与行映射，不含业务规则。 */
@Repository
public class VenueRepository {

    private final JdbcTemplate jdbcTemplate;

    public VenueRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 一行查询结果 → 一个 Venue 对象；无状态公式，定义一次全类复用。
     *
     * <p>布尔类列（circle_ok / official_eval_done / …）库里是 TINYINT，这里原样取 int，
     * 转 true/false 只发生在 H5 出参的 VO 层 —— 实体保持「跟库同形」，避免两套语义在中间层打架。
     */
    private static final RowMapper<Venue> VENUE_MAPPER = (rs, rowNum) -> {
        Venue venue = new Venue();
        venue.setId(rs.getLong("id"));
        venue.setName(rs.getString("name"));
        venue.setAddress(rs.getString("address"));
        venue.setLng(rs.getBigDecimal("lng"));
        venue.setLat(rs.getBigDecimal("lat"));
        venue.setCity(rs.getString("city"));
        venue.setAirspace(rs.getString("airspace"));
        venue.setHeightM(rs.getObject("height_m", Integer.class));
        venue.setClearRadiusM(rs.getObject("clear_radius_m", Integer.class));
        venue.setEdgeRatio(rs.getBigDecimal("edge_ratio"));
        venue.setLaunchAreaM2(rs.getObject("launch_area_m2", Integer.class));
        venue.setProjectionMarginM(rs.getObject("projection_margin_m", Integer.class));
        venue.setCircleOk(rs.getInt("circle_ok"));
        venue.setCrowd(rs.getObject("crowd", Integer.class));
        venue.setPower(rs.getString("power"));
        venue.setDistanceToCityKm(rs.getBigDecimal("distance_to_city_km"));
        venue.setDailyCapacity(rs.getObject("daily_capacity", Integer.class));
        venue.setSlotCapacity(rs.getObject("slot_capacity", Integer.class));
        venue.setMaxDronesCap(rs.getObject("max_drones_cap", Integer.class));
        venue.setPermit(rs.getString("permit"));
        venue.setOfficialEvalDone(rs.getInt("official_eval_done"));
        venue.setUsesSpecificFrequency(rs.getInt("uses_specific_frequency"));
        venue.setEmcComplex(rs.getInt("emc_complex"));
        venue.setBorder(rs.getInt("border"));
        venue.setBorderDistanceKm(rs.getObject("border_distance_km", Integer.class));
        venue.setAirportZone(rs.getInt("airport_zone"));
        venue.setVirtual(rs.getInt("is_virtual"));
        venue.setNote(rs.getString("note"));
        venue.setSourceType(rs.getString("source_type"));
        venue.setSourceRef(rs.getString("source_ref"));
        venue.setMeasuredAt(rs.getObject("measured_at", LocalDate.class));
        venue.setValidUntil(rs.getObject("valid_until", LocalDate.class));
        venue.setEnabled(rs.getInt("enabled"));
        venue.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        venue.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        venue.setDeleted(rs.getInt("deleted"));
        venue.setDeletedAt(rs.getObject("deleted_at", LocalDateTime.class));
        return venue;
    };

    /**
     * 明确列出要查的列，不用 SELECT *（表结构变更时更稳、也不查多余数据）。
     *
     * <p>{@code is_virtual} 而不是 {@code virtual}：VIRTUAL 是 MySQL 的关键字（生成列修饰符），
     * 裸用作列名会把 ADD COLUMN 解析成生成列而报 1064。Java 字段与 H5 出参仍叫 virtual，
     * 只在 SQL 这一层用 is_virtual，映射收口于本类。
     */
    private static final String COLUMNS =
            "id, name, address, lng, lat, city, airspace, height_m, clear_radius_m, edge_ratio, "
            + "launch_area_m2, projection_margin_m, circle_ok, crowd, power, distance_to_city_km, "
            + "daily_capacity, slot_capacity, max_drones_cap, permit, official_eval_done, "
            + "uses_specific_frequency, emc_complex, border, border_distance_km, airport_zone, "
            + "is_virtual, note, source_type, source_ref, measured_at, valid_until, "
            + "enabled, created_at, updated_at, deleted, deleted_at";

    /** 可写业务列（新增与修改共用一份，避免两条 SQL 的列清单漂移） */
    private static final String WRITABLE_COLUMNS =
            "name, address, lng, lat, city, airspace, height_m, clear_radius_m, edge_ratio, "
            + "launch_area_m2, projection_margin_m, circle_ok, crowd, power, distance_to_city_km, "
            + "daily_capacity, slot_capacity, max_drones_cap, permit, official_eval_done, "
            + "uses_specific_frequency, emc_complex, border, border_distance_km, airport_zone, "
            + "is_virtual, note, source_type, source_ref, measured_at, valid_until, enabled";

    /** WRITABLE_COLUMNS 的占位符个数：改列清单时这里必须跟着改，编译期查不出来 */
    private static final int WRITABLE_COUNT = 32;

    /** 查询所有「未删除」的场地（含启用与停用，停用态由前端按 enabled 标记展示），按 id 升序 */
    public List<Venue> findAllVenues() {
        String sql = "SELECT " + COLUMNS
                + " FROM venues WHERE deleted = 0 ORDER BY id";
        return jdbcTemplate.query(sql, VENUE_MAPPER);
    }

    /**
     * 查询所有「未删除且启用」的场地，按 id 升序。
     *
     * <p>H5 公开列表专用：停用场地不该出现在用户可选的清单里（管理端那是另一回事，
     * 它要看到停用项才能重新启用）。过滤放在 SQL 而不是 Service，是因为这张表将来会长，
     * 让数据库先筛掉比例不小的停用行比全量取回再滤更划算。
     */
    public List<Venue> findEnabledVenues() {
        // permit = 'GRANTED'：官方许可还在办理中（PENDING）、明确不批（NONE）或未填（NULL）的场地
        // 都不进 H5 可预约清单 —— 用户对着「办理中」的场地下单，排期时才发现这个场地根本接不了，
        // 比少显示一个场地糟糕得多。管理端走 listVenues()，那边必须看得到全部才能办许可、改状态。
        String sql = "SELECT " + COLUMNS
                + " FROM venues WHERE deleted = 0 AND enabled = 1 AND permit = 'GRANTED' ORDER BY id";
        return jdbcTemplate.query(sql, VENUE_MAPPER);
    }

    /** 新增场地 */
    public void insert(Venue venue) {
        String sql = "INSERT INTO venues (" + WRITABLE_COLUMNS + ") VALUES ("
                + placeholders(WRITABLE_COUNT) + ")";
        jdbcTemplate.update(sql, writableArgs(venue));
    }

    /** 按 id 查询单个「未删除」场地，找不到返回 Optional.empty()（风格对齐 AdminUserRepository） */
    public Optional<Venue> findById(Long id) {
        String sql = "SELECT " + COLUMNS + " FROM venues WHERE id = ? AND deleted = 0 LIMIT 1";
        List<Venue> list = jdbcTemplate.query(sql, VENUE_MAPPER, id);
        return list.stream().findFirst();
    }

    /** 按 id 修改业务字段（含启用状态）；updated_at 由数据库 ON UPDATE 自动刷新，返回受影响行数 */
    public int update(Venue venue) {
        String sql = "UPDATE venues SET "
                + "name = ?, address = ?, lng = ?, lat = ?, city = ?, airspace = ?, height_m = ?, "
                + "clear_radius_m = ?, edge_ratio = ?, launch_area_m2 = ?, projection_margin_m = ?, "
                + "circle_ok = ?, crowd = ?, power = ?, distance_to_city_km = ?, daily_capacity = ?, "
                + "slot_capacity = ?, max_drones_cap = ?, permit = ?, official_eval_done = ?, "
                + "uses_specific_frequency = ?, emc_complex = ?, border = ?, border_distance_km = ?, "
                + "airport_zone = ?, is_virtual = ?, note = ?, "
                + "source_type = ?, source_ref = ?, measured_at = ?, valid_until = ?, enabled = ? "
                + "WHERE id = ? AND deleted = 0";
        Object[] args = java.util.Arrays.copyOf(writableArgs(venue), WRITABLE_COUNT + 1);
        args[WRITABLE_COUNT] = venue.getId();
        return jdbcTemplate.update(sql, args);
    }

    /** 只更新启用状态（管理端「字段只读、仅留开关」专用），不动任何档案字段 */
    public int updateEnabled(Long id, Integer enabled) {
        String sql = "UPDATE venues SET enabled = ? WHERE id = ? AND deleted = 0";
        return jdbcTemplate.update(sql, enabled, id);
    }

    /** 软删除：把 deleted 置 1 并记录删除时间，不真正 DELETE 数据，返回受影响行数 */
    public int softDeleteById(Long id) {
        String sql = "UPDATE venues SET deleted = 1, deleted_at = NOW(3) "
                + "WHERE id = ? AND deleted = 0";
        return jdbcTemplate.update(sql, id);
    }

    /** 生成 n 个以逗号分隔的 ? 占位符 */
    private static String placeholders(int n) {
        StringBuilder sb = new StringBuilder(n * 3);
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append('?');
        }
        return sb.toString();
    }

    /**
     * 把实体按 {@link #WRITABLE_COLUMNS} 的顺序摊成参数数组。
     *
     * <p>顺序错了不会报错，只会把「面积写成真高」这类脏数据安静落库，所以两处紧挨着写，
     * 任何一个字段增删都必须同时改 {@link #WRITABLE_COLUMNS}、{@link #WRITABLE_COUNT}
     * 与本方法（update 的 SET 清单是第三处）。
     */
    private static Object[] writableArgs(Venue v) {
        return new Object[]{
                v.getName(),
                v.getAddress(),
                v.getLng(),
                v.getLat(),
                v.getCity(),
                v.getAirspace(),
                v.getHeightM(),
                v.getClearRadiusM(),
                v.getEdgeRatio(),
                v.getLaunchAreaM2(),
                v.getProjectionMarginM(),
                v.getCircleOk(),
                v.getCrowd(),
                v.getPower(),
                v.getDistanceToCityKm(),
                v.getDailyCapacity(),
                v.getSlotCapacity(),
                v.getMaxDronesCap(),
                v.getPermit(),
                v.getOfficialEvalDone(),
                v.getUsesSpecificFrequency(),
                v.getEmcComplex(),
                v.getBorder(),
                v.getBorderDistanceKm(),
                v.getAirportZone(),
                v.getVirtual(),
                v.getNote(),
                v.getSourceType(),
                v.getSourceRef(),
                v.getMeasuredAt(),
                v.getValidUntil(),
                v.getEnabled()
        };
    }
}