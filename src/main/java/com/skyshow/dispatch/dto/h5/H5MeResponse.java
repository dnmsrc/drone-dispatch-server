package com.skyshow.dispatch.dto.h5;

/**
 * H5 刷新登录态响应：{@code { user }}（GET /api/h5/auth/me）。
 * 前端刷新页面后用它确认 token 仍有效并恢复本地 user。
 */
public record H5MeResponse(H5UserVO user) {
}
