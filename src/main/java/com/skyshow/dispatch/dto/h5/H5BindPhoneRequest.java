package com.skyshow.dispatch.dto.h5;

/**
 * 绑定手机号请求体：{@code { phone, code }}。
 *
 * <p>验证码是合并的唯一合法性来源：只有短信发到这个号、且校验通过，才说明该手机号
 * 归当前操作人所有，才允许把已挂在该号上的另一个账号并过来（契约第二节）。
 */
public record H5BindPhoneRequest(String phone, String code) {
}
