package com.skyshow.dispatch.dto.venue;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新增场地请求体：接收前端新增表单提交的字段。
 * id、时间戳、软删除标记等系统字段不接收；enabled 由表单开关提交，
 * 不传时由 Service 兜底为启用（对齐前端开关默认打开）。
 *
 * <p><b>只有 name 必填</b>，其余全部可空 —— 真实业务里允许「先把场地建出来，实测数据后补」，
 * 这跟原型管理端只填名称/地址/坐标的用法一致。空档案的场地由 Service 落成
 * {@code virtual=1}（未实测），H5 只给「预判定 · 待实地勘察」，不会拿残缺数据去算容量。
 *
 * <p><b>布尔字段用 Boolean 而非 boolean</b>：装箱的 null 表达「本次没提交」，与 false（明确关闭）
 * 是两回事。新增时 null 一律取数据库默认值，不能把「未提交」当成「关闭」——否则前端少传一个
 * 开关就会把「已评估 / 已取得许可」这类合规结论静默改掉。
 *
 * <p>字段顺序与 {@link VenueUpdateRequest}、{@code VenueRepository.WRITABLE_COLUMNS} 保持一致，
 * 便于三处对照检查；数值与枚举的取值范围由 VenueService 校验（枚举白名单见 VenueCodes）。
 */
public record VenueCreateRequest(
        /* ── 基础信息 ── */
        String name,
        String address,
        BigDecimal lng,
        BigDecimal lat,
        Boolean enabled,
        /** 所在城市编码（字典 venue_city） */
        String city,
        /** 空域性质：FIT 适飞 / CONTROLLED 管制 */
        String airspace,
        /* ── 物理条件（实测） ── */
        Integer heightM,
        Integer clearRadiusM,
        BigDecimal edgeRatio,
        Integer launchAreaM2,
        Integer projectionMarginM,
        Boolean circleOk,
        Integer crowd,
        String power,
        BigDecimal distanceToCityKm,
        /* ── 容量与档期 ── */
        Integer dailyCapacity,
        Integer slotCapacity,
        Integer maxDronesCap,
        /* ── 合规档案 ── */
        String permit,
        Boolean officialEvalDone,
        Boolean usesSpecificFrequency,
        Boolean emcComplex,
        Boolean border,
        Integer borderDistanceKm,
        Boolean airportZone,
        /* ── 档案状态与展示 ── */
        /** 未实测标记：不传时由 Service 按「物理条件是否齐全」推断，齐全=已实测、不齐=未实测 */
        Boolean virtual,
        String note,
        /* ── 档案来源与时效（合规结论会过期） ── */
        /** 来源类型（字典 venue_source_type）：POI/SURVEY/GOV_DOC/OFFLINE_PERMIT/STRATEGY */
        String sourceType,
        /** 来源引用：文号、评估报告编号、许可文件号 */
        String sourceRef,
        /** 实测日期；来源是文件时填文件生效日期 */
        LocalDate measuredAt,
        /** 有效期至；不传 = 未登记（不降级，但不得宣称仍在有效期） */
        LocalDate validUntil) {
}