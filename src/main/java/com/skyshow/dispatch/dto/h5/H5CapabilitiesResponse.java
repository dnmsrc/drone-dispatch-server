package com.skyshow.dispatch.dto.h5;

/**
 * H5 登录能力探测：后端自己告诉前端「我能提供哪条登录通道」，前端与自检脚本不用猜配置。
 *
 * <p>存在的理由：微信网页授权能不能用，取决于<b>运行中那台后端</b>的
 * {@code app.wechat.enabled} 与 AppID/AppSecret 是否齐全，前端从 .env 里看不出来
 * （AppSecret 根本不在前端）。过去只能靠文档让人手动对齐，配错了表现还是「跳过去又回来了」。
 *
 * <p>这里只暴露<b>布尔能力</b>，不含 AppID、更不含 AppSecret，匿名可访问无风险。
 *
 * @param wechat  后端能否真正发起微信授权（enabled 且 AppID/AppSecret 都已配置）。
 *                false 时前端应当直接给手机号验证码通道，而不是显示一张点了必然报错的授权卡。
 * @param smsDemo 是否会把固定验证码回给前端展示（仅本地演示为 true，生产必须 false）。
 */
public record H5CapabilitiesResponse(boolean wechat, boolean smsDemo) {
}