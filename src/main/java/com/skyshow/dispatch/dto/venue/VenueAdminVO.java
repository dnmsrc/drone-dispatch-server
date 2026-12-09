package com.skyshow.dispatch.dto.venue;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 管理端场地出参（{@code GET /api/venues}、{@code GET /api/venues/{id}}）。
 *
 * <p><b>为什么不能再直接吐实体：</b>实体字段由表结构决定，直接把 {@code Venue} 当响应体会让
 * 内部审计列（{@code deleted} / {@code deletedAt} / {@code createdAt} / {@code updatedAt}）
 * 跟着漏给前端，前端只能在适配层手动过滤（见 web 仓 {@code src/api/venue.ts} 的说明）；
 * 一旦表结构增删列，接口契约就被动跟着变。
 *
 * <p><b>取值口径：不做任何归一</b> —— 与改造前直接吐实体完全一致。
 * <ul>
 *   <li>{@code enabled} 与各档案开关保持 {@code 1 / 0} 整数，不转布尔：
 *       管理端适配层按 {@code dto.enabled === 1} 硬比较，改成布尔会让列表全部显示「停用」；</li>
 *   <li>数值字段保持原值，{@code null} 表示未填写，不补 0。</li>
 * </ul>
 *
 * <p>H5 用户端另用 {@link VenuePublicVO}：那边要布尔化、要过滤停用项、还要算档案完整度，
 * 与管理端需求不同，两套出参刻意不共用。
 */
public record VenueAdminVO(
        Long id,
        String name,
        String address,
        BigDecimal lng,
        BigDecimal lat,
        /** 启用状态：1 启用 / 0 停用 */
        Integer enabled,

        /* ── 基础与空域 ── */
        /** 所在城市编码（字典 venue_city） */
        String city,
        /** 空域性质：CONTROLLED 管制 / FIT 适飞 */
        String airspace,

        /* ── 物理条件（实测） ── */
        /** 表演真高（m） */
        Integer heightM,
        /** 实测净空中心半径（m） */
        Integer clearRadiusM,
        /** 边缘水平距离 / 飞行高度（倍） */
        BigDecimal edgeRatio,
        /** 起降区面积（m²） */
        Integer launchAreaM2,
        /** 画面垂直投射地面边界外延（m） */
        Integer projectionMarginM,
        /** 圈层防护是否落实：1 是 / 0 否 */
        Integer circleOk,
        /** 场地默认观众规模（人） */
        Integer crowd,
        /** 供电条件，自由文本 */
        String power,
        /** 距市区（km） */
        BigDecimal distanceToCityKm,

        /* ── 容量与档期 ── */
        /** 该场地每日可接单数 */
        Integer dailyCapacity,
        /** 该场地单时段容量 */
        Integer slotCapacity,
        /** 场地硬上限（架） */
        Integer maxDronesCap,

        /* ── 合规档案 ── */
        /** 场地管理方许可：GRANTED / PENDING / NONE */
        String permit,
        /** 是否已做过初次活动可行性评估：1 是 / 0 否 */
        Integer officialEvalDone,
        /** 是否使用型号核准的特定频率：1 是 / 0 否 */
        Integer usesSpecificFrequency,
        /** 电磁环境是否复杂：1 是 / 0 否 */
        Integer emcComplex,
        /** 是否边境地区：1 是 / 0 否 */
        Integer border,
        /** 距国（边）境距离（km） */
        Integer borderDistanceKm,
        /** 是否机场净空保护区：1 是 / 0 否 */
        Integer airportZone,

        /* ── 档案状态与来源时效 ── */
        /** 未实测标记：1 未实测 / 0 已实测 */
        Integer virtual,
        /** 场地档案备注 */
        String note,
        /** 数据来源类型（字典 venue_source_type） */
        String sourceType,
        /** 来源引用：政府公告文号、评估报告编号、许可文件号 */
        String sourceRef,
        /** 实测日期 */
        LocalDate measuredAt,
        /** 有效期至 */
        LocalDate validUntil) {
}