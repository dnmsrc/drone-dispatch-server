package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.InputLimits;
import com.skyshow.dispatch.common.VenueCodes;
import com.skyshow.dispatch.dto.venue.VenueAdminVO;
import com.skyshow.dispatch.dto.venue.VenueCreateRequest;
import com.skyshow.dispatch.dto.venue.VenuePublicListVO;
import com.skyshow.dispatch.dto.venue.VenuePublicVO;
import com.skyshow.dispatch.dto.venue.VenueUpdateRequest;
import com.skyshow.dispatch.entity.Venue;
import com.skyshow.dispatch.repository.VenueRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 场地业务服务：查询、档案校验、对外（H5）出参装配。
 *
 * <p>这个类承担三件不该散到 controller 的事：
 * <ol>
 *   <li><b>档案校验</b>：枚举白名单 + 数值区间 + 「已实测必须齐全」三层，把脏数据挡在落库前；</li>
 *   <li><b>档案状态推断</b>：新增时如果没传 {@code virtual}，按物理条件是否齐全推断；</li>
 *   <li><b>出参归一</b>：TINYINT → Boolean、空串 → null、并算 {@code profileLevel}。</li>
 * </ol>
 *
 * <p><b>为什么数值区间要校验：</b>这些字段直接参与 H5 的判定与报价计算，
 * 不是展示用的。一个 {@code edgeRatio=0.1} 会让判定单永久「不通过」，
 * 一个 {@code heightM=99999} 会让审批周期算错，而落库本身一句话都不报。
 */
@Service
public class VenueService {

    /** 合法经纬度范围（WGS84）：超出即视为地图选点 / 地址解析异常，不能入库 */
    private static final BigDecimal LNG_MIN = new BigDecimal("-180");
    private static final BigDecimal LNG_MAX = new BigDecimal("180");
    private static final BigDecimal LAT_MIN = new BigDecimal("-90");
    private static final BigDecimal LAT_MAX = new BigDecimal("90");

    /** 边距倍数上限 3：团体标准只要求 ≥ 1.5，给到 3 已覆盖极端场地；再大基本是录错单位 */
    private static final BigDecimal EDGE_RATIO_MAX = new BigDecimal("3");

    private final VenueRepository venueRepository;

    public VenueService(VenueRepository venueRepository) {
        this.venueRepository = venueRepository;
    }

    /* ═══════════════════ 查询 ═══════════════════ */

    /** 查询全部未删除的场地列表（含停用态）；仅过滤软删数据，启用与否交由前端展示 */
    public List<VenueAdminVO> listVenues() {
        return venueRepository.findAllVenues().stream()
                .map(this::toAdminVO)
                .toList();
    }

    /**
     * H5 场地列表：只返回「未删除 + 启用」的场地，按 id 升序。
     *
     * <p>公开信息不该暴露停用项 —— 用户照着停用场地下单，后面排期会发现这个场地已不接单。
     * 管理端另走 {@link #listVenues()}，那里必须看得到停用项才能重新启用。
     */
    public VenuePublicListVO listPublicVenues() {
        List<VenuePublicVO> list = venueRepository.findEnabledVenues().stream()
                .map(this::toPublicVO)
                .toList();
        return new VenuePublicListVO(list);
    }

    /** 查询单个场地详情；不存在或已删除统一按 404 抛出 */
    public VenueAdminVO getVenueDetail(Long id) {
        return toAdminVO(venueRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "场地不存在或已删除")));
    }

    /* ═══════════════════ 写入 ═══════════════════ */

    /** 新增场地：校验入参 → DTO 转实体 → 交给 Repository 落库 */
    public void createVenue(VenueCreateRequest request) {
        // 1. 基础字段：名称必填（≤100 字）、地址选填（≤200 字）——长度对齐 DB 列宽，
        //    否则超长输入会先撞 MySQL 的 Data too long 再兜成 500
        String name = InputLimits.require(request.name(), InputLimits.VENUE_NAME, "场地名称");
        String address = InputLimits.optional(request.address(), InputLimits.VENUE_ADDRESS, "详细地址");
        validateCoordinates(request.lng(), request.lat());

        // 2. DTO → 实体。基础 5 字段走全量语义，档案 23 字段走「没传就留空」语义
        Venue venue = new Venue();
        venue.setName(name);
        venue.setAddress(address);
        venue.setLng(request.lng());
        venue.setLat(request.lat());
        // enabled 随新增表单的开关提交；不传时兜底为启用（对齐前端开关默认打开）
        venue.setEnabled(toEnabledFlag(request.enabled() == null || request.enabled()));

        venue.setCity(codeOrNull(request.city()));
        venue.setAirspace(codeOrNull(request.airspace()));
        venue.setHeightM(request.heightM());
        venue.setClearRadiusM(request.clearRadiusM());
        venue.setEdgeRatio(request.edgeRatio());
        venue.setLaunchAreaM2(request.launchAreaM2());
        venue.setProjectionMarginM(request.projectionMarginM());
        venue.setCircleOk(toTinyintOrZero(request.circleOk()));
        venue.setCrowd(request.crowd());
        venue.setPower(nullIfBlank(request.power()));
        venue.setDistanceToCityKm(request.distanceToCityKm());
        // 日历要有一个数才转得动（H5 写的是 venue.dailyCapacity || 1），没填就按 1 落库，
        // 让「未填」与「填了 1」在库里同形，避免前端兜底逻辑与库里数据两套口径
        venue.setDailyCapacity(request.dailyCapacity() == null ? 1 : request.dailyCapacity());
        venue.setSlotCapacity(request.slotCapacity() == null ? 1 : request.slotCapacity());
        venue.setMaxDronesCap(request.maxDronesCap());
        venue.setPermit(codeOrNull(request.permit()));
        venue.setOfficialEvalDone(toTinyintOrZero(request.officialEvalDone()));
        venue.setUsesSpecificFrequency(toTinyintOrZero(request.usesSpecificFrequency()));
        venue.setEmcComplex(toTinyintOrZero(request.emcComplex()));
        venue.setBorder(toTinyintOrZero(request.border()));
        venue.setBorderDistanceKm(request.borderDistanceKm());
        venue.setAirportZone(toTinyintOrZero(request.airportZone()));
        venue.setNote(nullIfBlank(request.note()));
        venue.setSourceType(codeOrNull(request.sourceType()));
        venue.setSourceRef(nullIfBlank(request.sourceRef()));
        venue.setMeasuredAt(request.measuredAt());
        venue.setValidUntil(request.validUntil());

        // 3. 档案状态：显式传了就以传的为准；没传就按「物理条件是否齐全」推断。
        //    这条推断让管理端两种用法都成立：只填名称 → 未实测；一次填全 → 已实测。
        boolean virtual = request.virtual() != null
                ? request.virtual()
                : !hasAllPhysics(venue);
        venue.setVirtual(toTinyint(virtual));

        // 4. 校验（含「已实测必须齐全」），再落库
        validateProfile(venue);
        venueRepository.insert(venue);
    }

    /**
     * 修改场地：先确认存在，再校验入参并把 DTO 搬上已受管的实体，最后落库。
     *
     * <p><b>两种合并语义</b>（与 VenueUpdateRequest 的注释一一对应）：
     * 基础 5 字段全量覆盖（旧表单一直这么传）；档案 23 字段 {@code null=保留}，
     * 否则改造前的管理端「只改地址」会把整份合规档案清空。
     */
    public void updateVenue(Long id, VenueUpdateRequest request) {
        // 1. 存在性校验：id 不存在 / 已软删都拦下，避免静默更新 0 行
        Venue venue = venueRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "场地不存在或已删除"));

        // 2. 基础字段全量校验，规则与新增保持一致（长度对齐 DB 列宽）
        String name = InputLimits.require(request.name(), InputLimits.VENUE_NAME, "场地名称");
        String address = InputLimits.optional(request.address(), InputLimits.VENUE_ADDRESS, "详细地址");
        validateCoordinates(request.lng(), request.lat());
        // 编辑表单的启用开关必传：缺失即视为非法请求，避免把启用态静默置空
        if (request.enabled() == null) {
            throw new BusinessException(400, "启用状态不能为空");
        }

        venue.setName(name);
        venue.setAddress(address);
        venue.setLng(request.lng());
        venue.setLat(request.lat());
        venue.setEnabled(toEnabledFlag(request.enabled()));

        // 3. 档案字段：传了才改。字符串传空串 = 清空（落 null），数值不提供清空通道
        if (request.city() != null) {
            venue.setCity(codeOrNull(request.city()));
        }
        if (request.airspace() != null) {
            venue.setAirspace(codeOrNull(request.airspace()));
        }
        if (request.heightM() != null) {
            venue.setHeightM(request.heightM());
        }
        if (request.clearRadiusM() != null) {
            venue.setClearRadiusM(request.clearRadiusM());
        }
        if (request.edgeRatio() != null) {
            venue.setEdgeRatio(request.edgeRatio());
        }
        if (request.launchAreaM2() != null) {
            venue.setLaunchAreaM2(request.launchAreaM2());
        }
        if (request.projectionMarginM() != null) {
            venue.setProjectionMarginM(request.projectionMarginM());
        }
        if (request.circleOk() != null) {
            venue.setCircleOk(toTinyint(request.circleOk()));
        }
        if (request.crowd() != null) {
            venue.setCrowd(request.crowd());
        }
        if (request.power() != null) {
            venue.setPower(nullIfBlank(request.power()));
        }
        if (request.distanceToCityKm() != null) {
            venue.setDistanceToCityKm(request.distanceToCityKm());
        }
        if (request.dailyCapacity() != null) {
            venue.setDailyCapacity(request.dailyCapacity());
        }
        if (request.slotCapacity() != null) {
            venue.setSlotCapacity(request.slotCapacity());
        }
        if (request.maxDronesCap() != null) {
            venue.setMaxDronesCap(request.maxDronesCap());
        }
        if (request.permit() != null) {
            venue.setPermit(codeOrNull(request.permit()));
        }
        if (request.officialEvalDone() != null) {
            venue.setOfficialEvalDone(toTinyint(request.officialEvalDone()));
        }
        if (request.usesSpecificFrequency() != null) {
            venue.setUsesSpecificFrequency(toTinyint(request.usesSpecificFrequency()));
        }
        if (request.emcComplex() != null) {
            venue.setEmcComplex(toTinyint(request.emcComplex()));
        }
        if (request.border() != null) {
            venue.setBorder(toTinyint(request.border()));
        }
        if (request.borderDistanceKm() != null) {
            venue.setBorderDistanceKm(request.borderDistanceKm());
        }
        if (request.airportZone() != null) {
            venue.setAirportZone(toTinyint(request.airportZone()));
        }
        if (request.virtual() != null) {
            venue.setVirtual(toTinyint(request.virtual()));
        }
        if (request.note() != null) {
            venue.setNote(nullIfBlank(request.note()));
        }
        if (request.sourceType() != null) {
            venue.setSourceType(codeOrNull(request.sourceType()));
        }
        if (request.sourceRef() != null) {
            venue.setSourceRef(nullIfBlank(request.sourceRef()));
        }
        // 日期类没有「清空」通道（同数值类）：null = 本次没提交。填错了要改，
        // 就传新日期；想彻底作废一条过期记录，正确做法是停用该场地而不是抹掉日期。
        if (request.measuredAt() != null) {
            venue.setMeasuredAt(request.measuredAt());
        }
        if (request.validUntil() != null) {
            venue.setValidUntil(request.validUntil());
        }

        // 4. 校验合并后的结果（不是校验请求体）：先改字段再校验，
        //    这样「只提交 measuredAt 那部分」也能按完整档案判断是否齐全
        validateProfile(venue);
        venueRepository.update(venue);
    }

    /**
     * 只切启用/停用。
     *
     * <p>与 {@link #updateVenue} 分开是刻意的：那条路径要求 name 与 enabled 都齐全，
     * 管理端改为「档案只读」后前端拼不出完整表单，硬拼就是每次点开关重写一遍地址。
     * 这里只写 {@code enabled} 一列，任何档案字段都不会被碰到。
     *
     * <p>不停用已软删的场地：findById 已过滤 deleted，404 即拦截。
     */
    public void updateEnabled(Long id, Boolean enabled) {
        if (enabled == null) {
            throw new BusinessException(400, "启用状态不能为空（true/false）");
        }
        venueRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "场地不存在或已删除"));
        venueRepository.updateEnabled(id, toEnabledFlag(enabled));
    }

    /** 软删除场地：不存在 / 已删除返回 404，成功无返回体 */
    public void deleteVenue(Long id) {
        venueRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "场地不存在或已删除"));
        venueRepository.softDeleteById(id);
    }

    /* ═══════════════════ 出参装配 ═══════════════════ */

    /**
     * 实体 → 管理端出参。
     *
     * <p>原值直出：不布尔化、不把空串归 null、不补 0 —— 与改造前直接返回实体时的 JSON 一致，
     * 只去掉 deleted / deletedAt / createdAt / updatedAt 四个内部审计列。
     */
    private VenueAdminVO toAdminVO(Venue v) {
        return new VenueAdminVO(
                v.getId(),
                v.getName(),
                v.getAddress(),
                v.getLng(),
                v.getLat(),
                v.getEnabled(),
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
                v.getValidUntil());
    }

    /**
     * 实体 → H5 出参。
     *
     * <p>布尔转 true/false、字符串空串归 null（「未填写」不要伪装成"填了空字符串"）、
     * 数值原样保留 null（null 表示未实测，0 表示实测为零，两者不能混）。
     */
    private VenuePublicVO toPublicVO(Venue v) {
        return new VenuePublicVO(
                v.getId(),
                blankToNull(v.getCity()),
                v.getName(),
                v.getAddress(),
                v.getLng(),
                v.getLat(),
                blankToNull(v.getAirspace()),
                v.getHeightM(),
                v.getClearRadiusM(),
                v.getEdgeRatio(),
                v.getLaunchAreaM2(),
                v.getProjectionMarginM(),
                toBool(v.getCircleOk()),
                blankToNull(v.getPermit()),
                v.getCrowd(),
                blankToNull(v.getPower()),
                v.getDistanceToCityKm(),
                v.getDailyCapacity(),
                v.getSlotCapacity(),
                v.getMaxDronesCap(),
                toBool(v.getOfficialEvalDone()),
                toBool(v.getUsesSpecificFrequency()),
                toBool(v.getEmcComplex()),
                toBool(v.getBorder()),
                v.getBorderDistanceKm(),
                toBool(v.getAirportZone()),
                toBool(v.getVirtual()),
                blankToNull(v.getNote()),
                blankToNull(v.getSourceType()),
                blankToNull(v.getSourceRef()),
                v.getMeasuredAt(),
                v.getValidUntil(),
                profileLevel(v));
    }

    /**
     * 档案完整度分级（0/1/2），供 H5 决定「能不能报价、要不要标预判定」。
     *
     * <p>口径按需求文档 2.6，但判据用「字段是否真的能算出结果」而不是「填了几个字段」：
     * <ul>
     *   <li>0 仅点位：缺城市 / 空域 / 面积 / 硬上限 任一 → 容量算不出来，只能展示 + 预判定；</li>
     *   <li>2 可出确定结论：已实测（virtual=0）且实测物理条件齐全 + 场地许可已取得 + 官方评估已做
     *       + <b>档案未过期</b>（{@code valid_until} 非空且已过 → 强制降回 1；为空视为「未登记」，不降级）；</li>
     *   <li>1 可算容量：介于两者之间（能算容量区间，但结论仍需勘察或补齐许可）。</li>
     * </ul>
     */
    private int profileLevel(Venue v) {
        if (v.getCity() == null || v.getAirspace() == null
                || v.getLaunchAreaM2() == null || v.getLaunchAreaM2() <= 0
                || v.getMaxDronesCap() == null || v.getMaxDronesCap() <= 0) {
            return 0;
        }
        boolean surveyed = !toBool(v.getVirtual());
        boolean physicsComplete = v.getHeightM() != null && v.getClearRadiusM() != null
                && v.getEdgeRatio() != null && v.getProjectionMarginM() != null;
        boolean complianceDone = VenueCodes.PERMIT_GRANTED.equals(v.getPermit())
                && toBool(v.getOfficialEvalDone());
        // 有效期已过：结论本身就过期了，不能再当「确定结论」用 —— 拿过期空域文件去报价
        // 是真会出事的（原型 note 里就写着「原昆政发〔2026〕1 号已停用」）。
        // valid_until 为空视为「未登记」，不在这里降级：大部分场地拿不到官方有效期，
        // 空着就降级等于把所有未登记场地永久压成 L1，与「查不到先置空」的口径矛盾。
        boolean expired = v.getValidUntil() != null && v.getValidUntil().isBefore(LocalDate.now());
        if (surveyed && physicsComplete && complianceDone && !expired) {
            return 2;
        }
        return 1;
    }

    /* ═══════════════════ 校验 ═══════════════════ */

    /**
     * 档案校验三层：枚举白名单 → 数值区间 → 已实测必须齐全。
     *
     * <p>入参是「准备落库的实体」而不是请求体：修改接口只提交部分字段，
     * 按请求体校验会漏掉「库里原有的值 + 本次修改」组合出来的非法状态。
     */
    private void validateProfile(Venue v) {
        requireInSet(v.getCity(), VenueCodes.CITIES, "所在城市（city）");
        requireInSet(v.getAirspace(), VenueCodes.AIRSPACES, "空域性质（airspace）");
        requireInSet(v.getPermit(), VenueCodes.PERMITS, "场地许可（permit）");
        requireInSet(v.getSourceType(), VenueCodes.SOURCE_TYPES, "档案来源类型（sourceType）");

        requireRange(v.getHeightM(), 1, 1000, "表演真高（heightM）");
        requireRange(v.getClearRadiusM(), 0, 100000, "净空中心半径（clearRadiusM）");
        requireRange(v.getEdgeRatio(), BigDecimal.ZERO, EDGE_RATIO_MAX, "边缘距离倍数（edgeRatio）");
        requireRange(v.getLaunchAreaM2(), 1, 1_000_000, "起降区面积（launchAreaM2）");
        requireRange(v.getProjectionMarginM(), 0, 1000, "画面投射外延（projectionMarginM）");
        requireRange(v.getCrowd(), 0, 1_000_000, "观众规模（crowd）");
        requireRange(v.getDistanceToCityKm(), BigDecimal.ZERO, new BigDecimal("1000"), "距市区（distanceToCityKm）");
        requireRange(v.getDailyCapacity(), 1, 100, "每日可接单数（dailyCapacity）");
        requireRange(v.getSlotCapacity(), 1, 100, "单时段容量（slotCapacity）");
        requireRange(v.getMaxDronesCap(), 1, 10000, "场地硬上限（maxDronesCap）");
        // 距国境距离按公里记，国土纵深量级内；25000 m 的航测门槛是 25 km，不是这个列的单位
        requireRange(v.getBorderDistanceKm(), 0, 1000, "距国（边）境距离（borderDistanceKm）");

        InputLimits.optional(v.getPower(), InputLimits.VENUE_POWER, "供电条件");
        InputLimits.optional(v.getNote(), InputLimits.VENUE_NOTE, "场地备注");
        InputLimits.optional(v.getSourceRef(), InputLimits.VENUE_SOURCE_REF, "来源引用（文号）");

        // 有效期早于生效日期没有任何业务解释，几乎一定是录错（把两个输入框填反了）
        if (v.getMeasuredAt() != null && v.getValidUntil() != null
                && v.getValidUntil().isBefore(v.getMeasuredAt())) {
            throw new BusinessException(400, "有效期（valid_until）不能早于实测/生效日期（measured_at）");
        }

        // 已实测（virtual=0）的场地必须把物理条件补齐：这些列是 H5 容量/判定的输入，
        // 缺一个就会让 fitsTier() 拿到 null，页面显示「这个场地装不下任何规模」——
        // 那是错的结论，而且看起来像业务判断不像数据缺失，最难被发现。
        if (toBool(v.getVirtual())) {
            return;
        }
        List<String> missing = new ArrayList<>();
        if (v.getCity() == null) {
            missing.add("所在城市（city）");
        }
        if (v.getAirspace() == null) {
            missing.add("空域性质（airspace）");
        }
        if (v.getHeightM() == null) {
            missing.add("表演真高（heightM）");
        }
        if (v.getClearRadiusM() == null) {
            missing.add("净空中心半径（clearRadiusM）");
        }
        if (v.getEdgeRatio() == null) {
            missing.add("边缘距离倍数（edgeRatio）");
        }
        if (v.getLaunchAreaM2() == null) {
            missing.add("起降区面积（launchAreaM2）");
        }
        if (v.getProjectionMarginM() == null) {
            missing.add("画面投射外延（projectionMarginM）");
        }
        if (v.getMaxDronesCap() == null) {
            missing.add("场地硬上限（maxDronesCap）");
        }
        if (!missing.isEmpty()) {
            throw new BusinessException(400, "已实测场地（virtual=false）需补齐：" + String.join("、", missing)
                    + "；暂未实测请把 virtual 设为 true");
        }
    }

    /** 枚举白名单：空值放行（允许「还没填」），非空必须命中集合，否则 400 并列出可选值 */
    private void requireInSet(String value, Set<String> allowed, String field) {
        if (value == null) {
            return;
        }
        if (!allowed.contains(value)) {
            throw new BusinessException(400, field + "取值非法：「" + value + "」，可选 "
                    + String.join(" / ", allowed.stream().sorted().toList()));
        }
    }

    /** 整数区间：null 放行（未填），非空必须在 [min, max] 内 */
    private void requireRange(Integer value, int min, int max, String field) {
        if (value == null) {
            return;
        }
        if (value < min || value > max) {
            throw new BusinessException(400, field + "需在 " + min + " ~ " + max + " 之间（当前 " + value + "）");
        }
    }

    /** 小数区间：null 放行（未填），非空必须在 [min, max] 内 */
    private void requireRange(BigDecimal value, BigDecimal min, BigDecimal max, String field) {
        if (value == null) {
            return;
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new BusinessException(400, field + "需在 " + min.toPlainString() + " ~ "
                    + max.toPlainString() + " 之间（当前 " + value.toPlainString() + "）");
        }
    }

    /** 物理条件是否齐全（用于新增时推断 virtual）：只看 8 个参与容量计算的列 */
    private boolean hasAllPhysics(Venue v) {
        return v.getCity() != null
                && v.getAirspace() != null
                && v.getHeightM() != null
                && v.getClearRadiusM() != null
                && v.getEdgeRatio() != null
                && v.getLaunchAreaM2() != null
                && v.getProjectionMarginM() != null
                && v.getMaxDronesCap() != null;
    }

    /**
     * 经纬度校验：要么同时留空（未定位），要么同时有值且在合法范围内。
     *
     * <p>此前只要 JSON 类型对就能入库，(999,999) 这类坐标会让 H5 地图与导航直接跑飞。
     * 注意前端空值处理：现在前端用 {@code Number(form.lng)}，空串会变 0，从而落成 (0,0)——
     * (0,0) 本身合法但语义是「几内亚湾」，前端应改为空值传 null（见测试报告 BE-07 建议）。
     */
    private void validateCoordinates(BigDecimal lng, BigDecimal lat) {
        if (lng == null && lat == null) {
            return;
        }
        if (lng == null || lat == null) {
            throw new BusinessException(400, "经度和纬度需同时填写或同时留空");
        }
        if (lng.compareTo(LNG_MIN) < 0 || lng.compareTo(LNG_MAX) > 0) {
            throw new BusinessException(400, "经度需在 -180 ~ 180 之间（当前 " + lng.toPlainString() + "）");
        }
        if (lat.compareTo(LAT_MIN) < 0 || lat.compareTo(LAT_MAX) > 0) {
            throw new BusinessException(400, "纬度需在 -90 ~ 90 之间（当前 " + lat.toPlainString() + "）");
        }
    }

    /* ═══════════════════ 小工具（转换规则全类收口） ═══════════════════ */

    /** 前端布尔开关 → 数据库 TINYINT 启用标记：true=1 启用 / false=0 停用 */
    private Integer toEnabledFlag(boolean enabled) {
        return enabled ? 1 : 0;
    }

    /** Boolean → TINYINT；null 视为 false（新增场景的默认值） */
    private Integer toTinyintOrZero(Boolean value) {
        return Boolean.TRUE.equals(value) ? 1 : 0;
    }

    /** Boolean → TINYINT；调用方保证非 null */
    private Integer toTinyint(boolean value) {
        return value ? 1 : 0;
    }

    /** TINYINT → Boolean；null 视为 false */
    private boolean toBool(Integer value) {
        return value != null && value == 1;
    }

    /** 字符串去空白；空串归 null，避免库里出现「填了空字符串」这种第三态 */
    private String nullIfBlank(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }

    /** 枚举编码：去空白，空串归 null（保留原大小写，fit 与 GRANTED 的大小写规则不同） */
    private String codeOrNull(String value) {
        return nullIfBlank(value);
    }

    /** 出参用：库里可能是空串（存量数据），统一吐 null 表示「未填写」 */
    private String blankToNull(String value) {
        return nullIfBlank(value);
    }
}