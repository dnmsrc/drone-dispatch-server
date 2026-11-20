package com.skyshow.dispatch.dto.h5;

/**
 * 发送短信验证码请求体：{@code { phone }}。
 */
public record H5SmsCodeRequest(String phone) {
}
