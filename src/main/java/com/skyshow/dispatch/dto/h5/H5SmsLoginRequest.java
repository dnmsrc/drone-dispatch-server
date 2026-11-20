package com.skyshow.dispatch.dto.h5;

/**
 * 手机号验证码登录请求体：{@code { phone, code }}（演示通道）。
 */
public record H5SmsLoginRequest(String phone, String code) {
}
