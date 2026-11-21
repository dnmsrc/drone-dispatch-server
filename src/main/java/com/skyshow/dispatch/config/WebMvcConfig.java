package com.skyshow.dispatch.config;

import com.skyshow.dispatch.security.H5AuthInterceptor;
import com.skyshow.dispatch.security.JwtAuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册登录拦截器：管理端与管理端之外的用户端（H5）各一套，权限域互不交叉。
 *
 * <p>为什么要把 /api/h5/** 从管理端拦截器里排除、再单独挂一个 H5 拦截器：
 * 两个身份域的 subject 都只是数据库自增 id（admin_users.id / users.id），共用同一个
 * 拦截器就会出现「拿 users.id 去 admin_users 查」的越权路径。分开拦截 +
 * 各自校验令牌类型（{@code typ=user}）才是唯一安全的做法。
 *
 * <p>注意与 {@link CorsWebConfig} 的分工：CorsFilter 是 Servlet 过滤器、最高优先级，
 * 在拦截器之前处理跨域与 OPTIONS 预检；本类只负责登录态校验。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtAuthInterceptor jwtAuthInterceptor;
    private final H5AuthInterceptor h5AuthInterceptor;

    public WebMvcConfig(JwtAuthInterceptor jwtAuthInterceptor, H5AuthInterceptor h5AuthInterceptor) {
        this.jwtAuthInterceptor = jwtAuthInterceptor;
        this.h5AuthInterceptor = h5AuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtAuthInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        // 登录接口必须匿名可访问，否则拿不到 token
                        "/api/auth/login",
                        // 健康检查，供探活/监控使用
                        "/api/health",
                        // 演示异常接口，保持可直接访问
                        "/api/demo/error",
                        // H5 用户端只读：计价分组总闸状态、下单计价规则与退款阶梯，匿名可浏览（管理端写接口仍需 ADMIN）
                        "/api/pricing/group-status",
                        "/api/pricing/public",
                        "/api/pricing/refund-rules",
                        // H5 用户端只读：档期日历（可预约时段），匿名可浏览
                        "/api/schedule/public",
                        // H5 用户端整套接口由 H5AuthInterceptor 负责：
                        // 管理端拦截器绝不能碰用户令牌（subject 是 users.id，撞 admin_users.id 即越权）
                        "/api/h5/**"
                );

        // H5 用户端拦截器：只拦 /api/h5/**，匿名接口进白名单
        registry.addInterceptor(h5AuthInterceptor)
                .addPathPatterns("/api/h5/**")
                .excludePathPatterns(
                        // 场地清单：H5 场地页未登录也要渲染列表；只返回启用且未删除的场地
                        "/api/h5/venues",
                        // 登录能力探测：登录页要先问「这台后端能用哪条通道」，此刻还没有 token
                        "/api/h5/auth/capabilities",
                        // 微信登录：用一次性 code 换 openid，此刻还没有 token
                        "/api/h5/auth/wechat-login",
                        // 发送短信验证码：登录前动作，匿名
                        "/api/h5/auth/sms/code",
                        // 手机号验证码登录（演示通道）：登录前动作，匿名
                        "/api/h5/auth/sms/login"
                );
    }
}
