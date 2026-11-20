package com.skyshow.dispatch.dto.h5;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 发送短信验证码响应：{@code { ttl, demoCode }}。
 *
 * @param ttl      验证码有效期（秒），前端用于倒计时；服务端口径是 5 分钟（300 秒），
 *                 同号重发间隔另由 60 秒频控限制（超频时返回 429）。
 * @param demoCode 演示固定码，<b>仅演示开关打开时返回</b>；生产必须关闭并接入真实短信服务商。
 *                 用 NON_NULL 让关闭时该字段整个不出现，而不是返回 {@code "demoCode": null}。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record H5SmsCodeResponse(long ttl, String demoCode) {
}
