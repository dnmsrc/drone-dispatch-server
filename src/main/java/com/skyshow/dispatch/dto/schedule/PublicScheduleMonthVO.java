package com.skyshow.dispatch.dto.schedule;

import java.util.List;

/**
 * H5 匿名档期区间视图（GET /api/schedule/public）。
 *
 * <p>与管理端 {@link ScheduleMonthVO} 隔离：字段是用户端所需子集，
 * 内部备注与分时段已订明细不外露（见 {@link PublicScheduleDayVO}）。
 *
 * @param days              区间内每天
 * @param defaultSlots      全局默认可接单时段（H5 展示兜底用）
 * @param bookingWindowDays 预约窗口（天）
 */
public record PublicScheduleMonthVO(
        List<PublicScheduleDayVO> days,
        List<String> defaultSlots,
        Integer bookingWindowDays) {
}