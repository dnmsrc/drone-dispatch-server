package com.skyshow.dispatch.dto.venue;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * H5 用户端场地视图（GET /api/h5/venues 的 venues 元素）。
 *
 * <p>字段名与语义对齐原型 H5 的场地对象（{@code src/mock/engines/venues.js}），
 * 适配层拿到后可以零改名直通引擎（容量 / 判定 / 报价 / 日历都按这些键读）。
 *
 * <p><b>类型口径（与原型不同处就是这里最容易出问题）：</b>
 * <ul>
 *   <li>布尔一律 {@code true/false}，不吐 0/1 —— H5 引擎写的是 {@code venue.circleOk ? ... : ...}，
 *       数字 0 在 JS 里也是 falsy，但 {@code JSON} 里 0 与 false 混用会让排查时看不出真假；</li>
 *   <li>数值保留 {@code null} 而不是 0：null 是「未实测 / 未填写」，0 是「实测为零」。
 *       两者混同会让 {@code fitsTier()} 把「没数据」算成「装不下」；</li>
 *   <li>{@code enabled} / {@code deleted} / 时间戳一概不出参 —— 列表已在服务端过滤
 *       （{@code deleted=0 AND enabled=1}），H5 不关心，也不该让它看到停用项。</li>
 * </ul>
 *
 * <p>{@code profileLevel} 是服务端算好的档案完整度，H5 按级别渲染即可，不必自己拼判断：
 * 0 = 仅点位（只展示 + 预判定，不给容量、不报价）／1 = 可算容量（物理条件够了，出预判定区间）／
 * 2 = 可出确定结论（实测齐全 + 场地许可已取得 + 官方评估已做）。判定规则见 VenueService。
 */
public record VenuePublicVO(
        Long id,
        String city,
        String name,
        String address,
        BigDecimal lng,
        BigDecimal lat,
        String airspace,
        Integer heightM,
        Integer clearRadiusM,
        BigDecimal edgeRatio,
        Integer launchAreaM2,
        Integer projectionMarginM,
        Boolean circleOk,
        String permit,
        Integer crowd,
        String power,
        BigDecimal distanceToCityKm,
        Integer dailyCapacity,
        Integer slotCapacity,
        Integer maxDronesCap,
        Boolean officialEvalDone,
        Boolean usesSpecificFrequency,
        Boolean emcComplex,
        Boolean border,
        Integer borderDistanceKm,
        Boolean airportZone,
        Boolean virtual,
        String note,
        /* ── 档案来源与时效 ── */
        /** 来源类型（字典 venue_source_type）；H5 可据此决定要不要显示「数据来源」角标 */
        String sourceType,
        String sourceRef,
        /** 实测日期 / 文件生效日期 */
        LocalDate measuredAt,
        /** 有效期至；null = 未登记，H5 不得据此宣称仍在有效期 */
        LocalDate validUntil,
        Integer profileLevel) {
}