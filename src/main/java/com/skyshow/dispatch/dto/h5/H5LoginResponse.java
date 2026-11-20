package com.skyshow.dispatch.dto.h5;

/**
 * H5 登录成功响应（微信登录 / 短信验证码登录共用）：{@code { token, user, merged }}。
 *
 * @param token   H5 用户令牌（claim typ=user，subject=users.id）
 * @param user    登录后的账号（合并场景下 id 可能变成被并入的主账号）
 * @param merged  本次登录是否合并了另一个账号。登录通道本身不做合并（只认一个已验证身份），
 *                合并只发生在 bind-phone / bind-wechat（见 docs/账号合并契约.md），
 *                故当前恒为 false；字段保留以对齐 H5 前端契约与后续同机身份提示。
 */
public record H5LoginResponse(String token, H5UserVO user, boolean merged) {
}
