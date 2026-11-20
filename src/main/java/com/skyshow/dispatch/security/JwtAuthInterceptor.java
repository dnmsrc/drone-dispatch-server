package com.skyshow.dispatch.security;

import com.skyshow.dispatch.common.UnauthorizedException;
import com.skyshow.dispatch.config.JwtProperties;
import com.skyshow.dispatch.entity.AdminUser;
import com.skyshow.dispatch.repository.AdminUserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 管理端 JWT 登录拦截器：保护需要登录的 /api 接口（H5 用户端 /api/h5/** 已排除）。
 *
 * <p>处理顺序：CorsFilter（最高优先级过滤器）先处理跨域与 OPTIONS 预检，
 * 请求进入 DispatcherServlet 后才轮到本拦截器，因此这里对 OPTIONS 直接放行做双保险。
 * 其余请求必须携带形如 {@code Authorization: Bearer <token>} 的有效令牌，
 * 解析出的 {@link LoginUser} 存入 {@link LoginUserHolder} 供业务层使用。
 *
 * <p><b>令牌隔离</b>：管理端与 H5 用户端共用同一把 JWT 密钥，但身份域不同
 * （admin_users.id vs users.id）。用户端令牌带 {@code typ=user}，本拦截器遇到它必须直接
 * 拒绝——否则 users.id 会被当成 admin_users.id 去查库，两边 id 撞号时普通 C 端用户就
 * 能直接以管理员身份通过校验（越权漏洞）。
 */
@Component
public class JwtAuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final AdminUserRepository adminUserRepository;

    public JwtAuthInterceptor(JwtUtil jwtUtil, JwtProperties jwtProperties,
                              AdminUserRepository adminUserRepository) {
        this.jwtUtil = jwtUtil;
        this.jwtProperties = jwtProperties;
        this.adminUserRepository = adminUserRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检请求不带 token，直接放行（跨域头由 CorsFilter 负责）
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String header = request.getHeader(jwtProperties.getHeader());
        String prefix = jwtProperties.getTokenPrefix();
        if (header == null || !header.startsWith(prefix)) {
            throw new UnauthorizedException("未登录或登录已失效，请重新登录");
        }

        String token = header.substring(prefix.length()).trim();
        Claims claims;
        try {
            claims = jwtUtil.parseClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            // 过期、签名错误、格式非法等，统一按未认证处理
            throw new UnauthorizedException("登录凭证无效或已过期，请重新登录");
        }

        // 关键安全闸门：H5 用户端令牌严禁进入管理端接口。
        // 两类令牌同签名密钥，subject 分别来自 users.id / admin_users.id 两个自增序列；
        // 若不在此挡掉，users.id=1 的用户令牌会被当作管理员 id=1 去查 admin_users，
        // 恰好撞上初始管理员就能越权（见 LoginUserHolder 的域划分说明）。
        if (jwtUtil.isH5UserToken(claims)) {
            throw new UnauthorizedException("用户端令牌不能访问管理端接口，请使用管理员账号登录");
        }

        LoginUser tokenUser;
        try {
            tokenUser = jwtUtil.toLoginUser(claims);
        } catch (JwtException | IllegalArgumentException e) {
            // subject 不是合法数字等脏数据（parseClaims 已验签，这里只兜格式）
            throw new UnauthorizedException("登录凭证无效或已过期，请重新登录");
        }

        // 令牌只证明「签过名」，不证明账号此刻仍然有效。角色与启用状态一律以数据库为准：
        // 否则改角色、停用、删号之后旧 token 依旧能用到过期，默认密钥泄露时后果也被放大。
        AdminUser account = adminUserRepository.findById(tokenUser.getAdminId()).orElse(null);
        if (account == null) {
            throw new UnauthorizedException("账号不存在，请重新登录");
        }
        if (account.getEnabled() == null || account.getEnabled() != 1) {
            throw new UnauthorizedException("账号已停用，请联系管理员");
        }
        LoginUserHolder.set(new LoginUser(account.getId(), account.getUsername(),
                account.getRealName(), account.getRole()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 必须清理：Tomcat 线程池化复用，残留会导致下个请求串号
        LoginUserHolder.clear();
    }
}
