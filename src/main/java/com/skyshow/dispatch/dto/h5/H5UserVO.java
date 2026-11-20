package com.skyshow.dispatch.dto.h5;

/**
 * H5 用户对象（登录 / 刷新登录态 / 绑定接口统一使用），字段名与 H5 前端写死的契约一致。
 *
 * <p>三点刻意约定（前端已按此实现，不要改字段名或类型）：
 * <ul>
 *   <li>{@code id} 用<b>字符串</b>：BIGINT 超出 JS number 安全整数范围时不会丢精度，
 *       前端也一直按 string 使用；</li>
 *   <li>{@code phone} / {@code openid} 未绑定时返回空串 {@code ""}，不是 null——
 *       前端直接用真值判断「有没有绑」；</li>
 *   <li>{@code profileReady}：头像非空即为 true（微信 snsapi_base 登录拿不到昵称头像，
 *       要在「我的」里走 snsapi_userinfo 授权回填，见 POST /api/h5/user/wechat-profile）。</li>
 * </ul>
 */
public record H5UserVO(
        String id,
        String nickname,
        String avatar,
        String phone,
        String openid,
        boolean profileReady) {
}
