package com.skyshow.dispatch.dto.h5;

/**
 * H5 微信资料响应：{@code { nickname, avatar, openid }}（POST /api/h5/user/wechat-profile）。
 *
 * <p>只有走 snsapi_userinfo 授权才拿得到昵称头像；snsapi_base（登录用的静默授权）拿不到。
 */
public record H5ProfileVO(String nickname, String avatar, String openid) {
}
