package com.skyshow.dispatch.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预设表演场地，对应数据库表 venues。
 *
 * <p>场地不只是「名字 + 地址」：容量判定、合规判定、报价、日历四个引擎都读这里的档案字段，
 * 缺一个 {@code city} 或 {@code airspace}，算出来的报价与判定结论就是错的。字段依据是原型
 * H5 引擎实际读取的字段并集（venues.js / judge.js / judgeFee.js / pricing.js /
 * calendar.js / consult.js），而不是文档里的字段清单（文档正文计数与实际列表不一致，
 * 见 db/alter-venue-profile.sql 文件头）。
 *
 * <p>{@code virtual} 是档案状态开关，不是展示字段：
 * <ul>
 *   <li>1 = 未实测：物理条件允许为空，只能给「预判定 · 待实地勘察」，不出容量；</li>
 *   <li>0 = 已实测：Service 在写入时强制校验物理条件齐全，防止「标了实测却是空档案」——</li>
 * </ul>
 * 少了这层约束，前端 {@code fitsTier()} 会拿 null 或 0 去比，静默算成「这个场地装不下任何规模」。
 *
 * <p>TINYINT 列统一用 {@link Integer}（0/1），转换在 Service/VO 层收口；
 * 不用 boolean 是为了与库里其它开关列（enabled/deleted）保持同一种 Java 类型。
 */
public class Venue {
    private Long id;
    private String name;
    private String address;
    /** 经度，DECIMAL(10,6)，用 BigDecimal 不用 double */
    private BigDecimal lng;
    /** 纬度 */
    private BigDecimal lat;
    /** 启用状态：1 启用 / 0 停用，对应 TINYINT */
    private Integer enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 软删除：0 正常 / 1 已删 */
    private Integer deleted;
    private LocalDateTime deletedAt;

    /* ── 基础与空域 ── */

    /** 所在城市编码，取值见字典 venue_city（KM/DL/LJ/BS/BN/LC/QJ/YX） */
    private String city;
    /** 空域性质：FIT 适飞 / CONTROLLED 管制 */
    private String airspace;

    /* ── 物理条件（实测） ── */

    /** 表演真高（m） */
    private Integer heightM;
    /** 实测净空中心半径（m） */
    private Integer clearRadiusM;
    /** 边缘水平距离 / 飞行高度（倍） */
    private BigDecimal edgeRatio;
    /** 起降区面积（m²） */
    private Integer launchAreaM2;
    /** 画面垂直投射地面边界外延（m） */
    private Integer projectionMarginM;
    /** 圈层防护是否落实：1 落实 / 0 需补建 */
    private Integer circleOk;
    /** 场地默认观众规模（人） */
    private Integer crowd;
    /** 供电条件，自由文本（如「市电（380V/60A）」） */
    private String power;
    /** 距市区（km） */
    private BigDecimal distanceToCityKm;

    /* ── 容量与档期 ── */

    /** 该场地每日可接单数 */
    private Integer dailyCapacity;
    /** 该场地单时段容量 */
    private Integer slotCapacity;
    /** 场地硬上限（架） */
    private Integer maxDronesCap;

    /* ── 合规档案 ── */

    /** 场地管理方许可：GRANTED / PENDING / NONE */
    private String permit;
    /** 是否已做过初次活动可行性评估：1 已做 / 0 未做 */
    private Integer officialEvalDone;
    /** 是否使用型号核准的特定频率：1 是（免频率许可）/ 0 否 */
    private Integer usesSpecificFrequency;
    /** 电磁环境是否复杂：1 复杂 / 0 无强干扰源 */
    private Integer emcComplex;
    /** 是否边境地区：1 是 */
    private Integer border;
    /** 距国（边）境距离（km），仅 border=1 时有意义 */
    private Integer borderDistanceKm;
    /** 是否机场净空保护区：1 是 */
    private Integer airportZone;

    /* ── 展示与档案状态 ── */

    /** 未实测场地标记：1 未实测 / 0 已实测 */
    private Integer virtual;
    /** 场地档案备注（合规依据、实测结论） */
    private String note;

    /* ── 档案来源与时效（合规结论会过期） ── */

    /** 数据来源类型，字典 venue_source_type：POI / SURVEY / GOV_DOC / OFFLINE_PERMIT / STRATEGY */
    private String sourceType;
    /** 来源引用：政府公告文号、评估报告编号、许可文件号 */
    private String sourceRef;
    /** 实测日期；来源是文件时填文件生效日期 */
    private LocalDate measuredAt;
    /** 有效期至；null = 未登记（不降级，但不得宣称仍在有效期） */
    private LocalDate validUntil;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public BigDecimal getLng() {
        return lng;
    }

    public void setLng(BigDecimal lng) {
        this.lng = lng;
    }

    public BigDecimal getLat() {
        return lat;
    }

    public void setLat(BigDecimal lat) {
        this.lat = lat;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAirspace() {
        return airspace;
    }

    public void setAirspace(String airspace) {
        this.airspace = airspace;
    }

    public Integer getHeightM() {
        return heightM;
    }

    public void setHeightM(Integer heightM) {
        this.heightM = heightM;
    }

    public Integer getClearRadiusM() {
        return clearRadiusM;
    }

    public void setClearRadiusM(Integer clearRadiusM) {
        this.clearRadiusM = clearRadiusM;
    }

    public BigDecimal getEdgeRatio() {
        return edgeRatio;
    }

    public void setEdgeRatio(BigDecimal edgeRatio) {
        this.edgeRatio = edgeRatio;
    }

    public Integer getLaunchAreaM2() {
        return launchAreaM2;
    }

    public void setLaunchAreaM2(Integer launchAreaM2) {
        this.launchAreaM2 = launchAreaM2;
    }

    public Integer getProjectionMarginM() {
        return projectionMarginM;
    }

    public void setProjectionMarginM(Integer projectionMarginM) {
        this.projectionMarginM = projectionMarginM;
    }

    public Integer getCircleOk() {
        return circleOk;
    }

    public void setCircleOk(Integer circleOk) {
        this.circleOk = circleOk;
    }

    public Integer getCrowd() {
        return crowd;
    }

    public void setCrowd(Integer crowd) {
        this.crowd = crowd;
    }

    public String getPower() {
        return power;
    }

    public void setPower(String power) {
        this.power = power;
    }

    public BigDecimal getDistanceToCityKm() {
        return distanceToCityKm;
    }

    public void setDistanceToCityKm(BigDecimal distanceToCityKm) {
        this.distanceToCityKm = distanceToCityKm;
    }

    public Integer getDailyCapacity() {
        return dailyCapacity;
    }

    public void setDailyCapacity(Integer dailyCapacity) {
        this.dailyCapacity = dailyCapacity;
    }

    public Integer getSlotCapacity() {
        return slotCapacity;
    }

    public void setSlotCapacity(Integer slotCapacity) {
        this.slotCapacity = slotCapacity;
    }

    public Integer getMaxDronesCap() {
        return maxDronesCap;
    }

    public void setMaxDronesCap(Integer maxDronesCap) {
        this.maxDronesCap = maxDronesCap;
    }

    public String getPermit() {
        return permit;
    }

    public void setPermit(String permit) {
        this.permit = permit;
    }

    public Integer getOfficialEvalDone() {
        return officialEvalDone;
    }

    public void setOfficialEvalDone(Integer officialEvalDone) {
        this.officialEvalDone = officialEvalDone;
    }

    public Integer getUsesSpecificFrequency() {
        return usesSpecificFrequency;
    }

    public void setUsesSpecificFrequency(Integer usesSpecificFrequency) {
        this.usesSpecificFrequency = usesSpecificFrequency;
    }

    public Integer getEmcComplex() {
        return emcComplex;
    }

    public void setEmcComplex(Integer emcComplex) {
        this.emcComplex = emcComplex;
    }

    public Integer getBorder() {
        return border;
    }

    public void setBorder(Integer border) {
        this.border = border;
    }

    public Integer getBorderDistanceKm() {
        return borderDistanceKm;
    }

    public void setBorderDistanceKm(Integer borderDistanceKm) {
        this.borderDistanceKm = borderDistanceKm;
    }

    public Integer getAirportZone() {
        return airportZone;
    }

    public void setAirportZone(Integer airportZone) {
        this.airportZone = airportZone;
    }

    public Integer getVirtual() {
        return virtual;
    }

    public void setVirtual(Integer virtual) {
        this.virtual = virtual;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public void setSourceRef(String sourceRef) {
        this.sourceRef = sourceRef;
    }

    public LocalDate getMeasuredAt() {
        return measuredAt;
    }

    public void setMeasuredAt(LocalDate measuredAt) {
        this.measuredAt = measuredAt;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDate validUntil) {
        this.validUntil = validUntil;
    }

}