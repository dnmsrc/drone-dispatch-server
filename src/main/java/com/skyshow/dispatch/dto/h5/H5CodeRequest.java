package com.skyshow.dispatch.dto.h5;

/**
 * 只带微信授权 code 的请求体：wechat-login / wechat-profile / bind-wechat 共用。
 *
 * <p>微信网页授权回跳 URL 上的 {@code code} 是<b>一次性</b>的（且 5 分钟内有效），
 * 换过一次就失效，因此不缓存、不复用；拿不到时统一按 40001 报「缺少微信授权 code」。
 *
 * <p>未知字段（如 H5 当前额外携带的本机身份提示 phone/openid）会被 Jackson 忽略：
 * 登录/绑定只认服务端验证过的身份（微信 code 换出的 openid、短信验证码证明的手机号），
 * 客户端自称的身份不能作为合并依据。
 */
public record H5CodeRequest(String code) {
}
