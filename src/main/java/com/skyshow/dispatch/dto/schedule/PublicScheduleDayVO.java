package com.skyshow.dispatch.dto.schedule;

import java.util.List;

/**
 * H5 匿名档期视图中的单日（GET /api/schedule/public）。
 *
 * <p>与管理端 {@link ScheduleCellVO} 分开定义：公开接口只给「能不能约」，不给内部运营数据。
 * 刻意<b>不包含</b>：
 * <ul>
 *   <li>{@code bookedSlots} —— 分时段已订明细，等于把「哪天哪个时段卖了几单」公开给匿名调用方；</li>
 *   <li>{@code note} —— 内部运营备注（如「店庆包场」），不应出现在用户端；</li>
 *   <li>{@code slotsOverridden} —— 内部配置状态，用户端无意义。</li>
 * </ul>
 *
 * @param date      日期 YYYY-MM-DD
 * @param closed    是否休整日（用户端据此置灰）
 * @param slots     当日时段（含已订满的，用于展示时段表）
 * @param openSlots 仍可预约的时段（已订满的已过滤）
 * @param limit     当日名额 = slots 时段数
 * @param booked    当日已订总数（聚合值，用户端只用于「余 N / 满档」展示，原型 H5 契约需要）
 */
public record PublicScheduleDayVO(
        String date,
        boolean closed,
        List<String> slots,
        List<String> openSlots,
        int limit,
        int booked) {
}