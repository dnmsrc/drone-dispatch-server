package com.skyshow.dispatch.dto.h5;

/**
 * H5 绑定身份结果：{@code { user, merged, movedOrders }}（bind-phone / bind-wechat 共用）。
 *
 * @param user        绑定/合并<b>之后</b>的账号。合并时是 target（被并入的主账号）的 id，
 *                    前端会整体替换本地 user，不留下旧 id。
 * @param merged      本次是否发生了账号合并（前端据此切换提示文案）
 * @param movedOrders 合并时从当前账号改挂到主账号的订单数；未合并时为 0。
 *                    前端用它提示「已合并，N 笔订单已转入」。
 */
public record H5BindResult(H5UserVO user, boolean merged, int movedOrders) {
}
