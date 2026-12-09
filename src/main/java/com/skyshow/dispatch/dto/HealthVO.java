package com.skyshow.dispatch.dto;

/**
 * 健康检查出参（{@code GET /api/health}）。
 *
 * <p>字段顺序即 JSON 输出顺序，保持与改造前 Map 拼装一致：
 * {@code status → db → time}，便于运维脚本按固定顺序肉眼比对。
 *
 * @param status 服务状态，正常固定 {@code ok}
 * @param db     数据库连通性：{@code connected} 连通 / {@code unknown} 未确认
 * @param time   服务端当前时间（ISO-8601 本地时间字符串）
 */
public record HealthVO(String status, String db, String time) {
}