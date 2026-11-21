package com.skyshow.dispatch.dto.venue;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 修改场地请求体：接收前端编辑表单提交的字段。
 * 改哪一条由 URL 上的 id 决定（{@code @PathVariable}），不放进 DTO；
 * 时间戳、软删除等系统字段同样不接收。
 *
 * <p><b>两种更新语义并存，是本 DTO 最容易踩的地方：</b>
 * <ul>
 *   <li><b>基础 5 字段（name / address / lng / lat / enabled）是「全量覆盖」</b>：沿用旧约定，
 *       enabled 缺失即 400，address 传空串就是清空。旧管理端表单一直这么传，不能悄悄改；</li>
 *   <li><b>档案 27 字段（city … validUntil）是「null = 保持不变」</b>：因为改造前的管理端
 *       编辑弹窗只提交 5 个字段，若这里也按全量覆盖处理，一次普通的「改个地址」就会
 *       把整套合规档案清空 —— 那种数据丢失既不报错也很难被发现。</li>
 * </ul>
 *
 * <p>想清空字符串类档案字段，传空串（{@code ""}）；想把场地退回「未实测」，
 * 传 {@code virtual=true}（此时物理条件允许为空）。数值类字段不提供「清空」通道：
 * 已实测场地要么填齐、要么先把 virtual 标回 true，不允许留下「实测但缺面积」的半状态。
 *
 * <p>布尔字段用 Boolean：null = 本次没提交（保留库里的值），false = 明确关闭。
 */
public record VenueUpdateRequest(
        /* ── 基础信息：全量覆盖（旧字段，语义不变） ── */
        String name,
        String address,
        BigDecimal lng,
        BigDecimal lat,
        Boolean enabled,
        /* ── 以下 23 个档案字段：null = 保留原值 ── */
        String city,
        String airspace,
        Integer heightM,
        Integer clearRadiusM,
        BigDecimal edgeRatio,
        Integer launchAreaM2,
        Integer projectionMarginM,
        Boolean circleOk,
        Integer crowd,
        String power,
        BigDecimal distanceToCityKm,
        Integer dailyCapacity,
        Integer slotCapacity,
        Integer maxDronesCap,
        String permit,
        Boolean officialEvalDone,
        Boolean usesSpecificFrequency,
        Boolean emcComplex,
        Boolean border,
        Integer borderDistanceKm,
        Boolean airportZone,
        Boolean virtual,
        String note,
        /* ── 档案来源与时效：同样是 null = 保留原值 ── */
        String sourceType,
        String sourceRef,
        LocalDate measuredAt,
        LocalDate validUntil) {
}