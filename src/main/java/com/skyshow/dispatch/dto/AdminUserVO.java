package com.skyshow.dispatch.dto;

/**
 * 当前登录人出参（不含密码哈希等敏感字段）。
 *
 * <p>命名与其余出参统一用 {@code VO} 后缀；该类型既作为 {@code /api/auth/me} 的 data，
 * 也作为登录响应 {@link LoginResponse#user()} 的元素，JSON 字段名仍是 {@code user}。
 */
public record AdminUserVO(Long id, String username, String realName, String role) {
}
