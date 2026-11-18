package com.skyshow.dispatch.dto.payment;

import java.math.BigDecimal;

/**
 * 支付配置保存请求体（PUT /api/payment-config）。
 *
 * <p>为什么用 BigDecimal 接而不是 Integer：Jackson 把 1.5 这类小数宽松反序列化到 Integer 时
 * 会<b>静默截断</b>成 1（管理员以为保存了 1.5 分钟，实际存 1 分钟）。用 BigDecimal 接住原值，
 * 由 Service 判定「必须是整数分钟内」，非整数直接 400（测试报告 BE-08）。
 *
 * @param payExpireMinutes 下单后支付时限（分钟），必须是 1-120 的整数，超时未付自动取消
 */
public record PaymentConfigUpdateRequest(
        BigDecimal payExpireMinutes) {
}