package com.skyshow.dispatch.dto.user;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户管理列表行（管理端 web「用户管理」页 user/list 的数据源）。
 *
 * <p>字段 = users 表基础档案 + 该用户的订单聚合，聚合口径与原型
 * mock-server {@code GET /api/admin/users} 逐条对齐：
 * <ul>
 *   <li>{@code orderCount}：该用户全部未软删订单数（含已取消 / 已退款）；</li>
 *   <li>{@code totalSpent}：已支付（paid_at 非空）且未取消 / 未退款的订单金额合计；</li>
 *   <li>{@code lastOrderAt}：最近一单的创建时间，从未下单为 {@code null}（前端展示「—」）。</li>
 * </ul>
 *
 * <p>与表字段的两点差异（都在 Service 收口，不散落到调用方）：
 * <ol>
 *   <li>phone 已脱敏（138****6601）：列表页只用于识别，完整号码留给详情 / 联系流程；</li>
 *   <li>avatar 为空串而非 null：列表按「昵称首字符」占位头像渲染，不依赖图片地址。</li>
 * </ol>
 *
 * <p>id 保持自增 BIGINT（number），由前端适配层转字符串，与 Venue 接口口径一致。
 * gender 沿用 users.gender 原值：0 未知 / 1 男 / 2 女。
 */
public record UserListItemVO(
        Long id,
        String nickname,
        String phone,
        Integer gender,
        String avatar,
        LocalDateTime createdAt,
        long orderCount,
        BigDecimal totalSpent,
        LocalDateTime lastOrderAt) {
}