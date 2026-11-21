package com.skyshow.dispatch.dto.venue;

/**
 * 只切启用/停用的请求体（{@code PUT /api/venues/{id}/enabled}）。
 *
 * <p><b>为什么不能复用 {@link VenueUpdateRequest}：</b>那个接口的基础 5 字段是全量覆盖，
 * {@code name} 与 {@code enabled} 缺一个就 400。管理端改为「字段只读、只留启用开关」后，
 * 前端手里并没有一份可信的 name/address/lng/lat 去拼整个表单 —— 真要它拼，
 * 等于每次点开关都顺带重写一遍地址，改错了还不报错。
 *
 * <p>用包装类型 {@link Boolean}：null 表示「没传」，Service 一律 400，
 * 不允许把「没提交」当成 false 静默停用。风格对齐
 * {@code dto.pricing.GroupSwitchUpdateRequest}。
 */
public record VenueEnabledRequest(Boolean enabled) {
}