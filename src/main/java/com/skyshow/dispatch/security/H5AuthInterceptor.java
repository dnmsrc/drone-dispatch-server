package com.skyshow.dispatch.security;

import com.skyshow.dispatch.common.H5UnauthorizedException;
import com.skyshow.dispatch.config.JwtProperties;
import com.skyshow.dispatch.entity.User;
import com.skyshow.dispatch.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * H5 用户端 JWT 拦截器：保护 /api/h5/** 中除白名单外的全部接口。
 *
 * <p>与 {@link JwtAuthInterceptor} 的分工：
 * <ul>
 *   <li>它只管管理端（admin_users.id），本类只管用户端（users.id）；</li>
 *   <li>两者都拒绝对方的令牌（靠 {@code typ=user} 区分），互不查对方的表；</li>
 *   <li>身份上下文分开放（{@link LoginUserHolder} vs {@link H5LoginUserHolder}），
 *       ThreadLocal 不共用容器，杜绝串号。</li>
 * </ul>
 *
 * <p>每个请求都按 subject 查一次 users（主键查询，代价可接受）：
 * 令牌只证明「签过名」，不证明账号此刻仍有效——软删、被合并、停用都得以数据库为准，
 * 否则账号注销后旧令牌还能继续用。
 *
 * <p><b>会话重指向</b>：账号合并后 source 变成影子账号（merged_into 指向 target），
 * 另一台设备上合并前的旧令牌 subject 仍是 source.id。这里顺着 merged_into 找到主账号，
 * 让那个会话继续可用——直接判未登录表现为「莫名其妙被踢」，且重新登录会按已迁走的
 * 身份位新建一个空账号，反而丢数据（契约第四节第 3 点）。
 */
@Component
public class H5AuthInterceptor implements HandlerInterceptor {

    /** 合并链最大回溯深度：正常只有一层，限制深度是防脏数据成环导致死循环。 */
    private static final int MAX_MERGE_DEPTH = 5;

    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final UserRepository userRepository;

    public H5AuthInterceptor(JwtUtil jwtUtil, JwtProperties jwtProperties,
                             UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.jwtProperties = jwtProperties;
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检不带 token，直接放行（跨域头由 CorsFilter 负责）
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String header = request.getHeader(jwtProperties.getHeader());
        String prefix = jwtProperties.getTokenPrefix();
        if (header == null || !header.startsWith(prefix)) {
            throw new H5UnauthorizedException("未登录或登录已失效，请重新登录");
        }

        String token = header.substring(prefix.length()).trim();
        Claims claims;
        try {
            claims = jwtUtil.parseClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw new H5UnauthorizedException("登录凭证无效或已过期，请重新登录");
        }

        // 管理端令牌不能串到用户端：它没有 typ=user，subject 是 admin_users.id。
        // 若放行，就会被当成 users.id 查库，撞号时管理员身份会落到某个 C 端账号上。
        if (!jwtUtil.isH5UserToken(claims)) {
            throw new H5UnauthorizedException("该登录凭证不能用于用户端接口，请重新登录");
        }

        Long userId;
        try {
            userId = jwtUtil.toH5UserId(claims);
        } catch (JwtException | IllegalArgumentException e) {
            throw new H5UnauthorizedException("登录凭证无效或已过期，请重新登录");
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getDeleted() == null || user.getDeleted() != 0) {
            throw new H5UnauthorizedException("账号不存在或已注销，请重新登录");
        }

        // 影子账号 → 主账号（合并后的旧会话重指向）
        user = resolveMergedTarget(user);

        H5LoginUserHolder.set(new H5LoginUser(
                user.getId(),
                user.getNickname() == null ? "" : user.getNickname(),
                user.getAvatar() == null ? "" : user.getAvatar(),
                user.getPhone() == null ? "" : user.getPhone(),
                user.getOpenid() == null ? "" : user.getOpenid()));
        return true;
    }

    /**
     * 顺着 merged_into 找到最终主账号。
     *
     * <p>主账号已被软删 / 不存在时判未登录：不能把影子账号当有效身份放行，
     * 否则后续下单元数据会挂在一个已合并的 id 上。
     */
    private User resolveMergedTarget(User user) {
        User current = user;
        for (int depth = 0; depth < MAX_MERGE_DEPTH; depth++) {
            Long targetId = current.getMergedInto();
            if (targetId == null) {
                return current;
            }
            User target = userRepository.findById(targetId).orElse(null);
            if (target == null || target.getDeleted() == null || target.getDeleted() != 0) {
                throw new H5UnauthorizedException("账号状态异常，请重新登录");
            }
            if (target.getMergedInto() == null) {
                return target;
            }
            current = target;
        }
        // 超过最大深度仍没到主账号：合并链异常（脏数据成环），按失效处理而不是放行
        throw new H5UnauthorizedException("账号状态异常，请重新登录");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // 必须清理：Tomcat 线程池化复用，残留会让下一个请求读到上一个人的身份
        H5LoginUserHolder.clear();
    }
}
