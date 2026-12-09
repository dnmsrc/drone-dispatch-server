package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.UnauthorizedException;
import com.skyshow.dispatch.config.JwtProperties;
import com.skyshow.dispatch.dto.AdminUserVO;
import com.skyshow.dispatch.dto.LoginRequest;
import com.skyshow.dispatch.dto.LoginResponse;
import com.skyshow.dispatch.entity.AdminUser;
import com.skyshow.dispatch.repository.AdminUserRepository;
import com.skyshow.dispatch.security.JwtUtil;
import com.skyshow.dispatch.security.LoginAttemptLimiter;
import com.skyshow.dispatch.security.LoginUser;
import com.skyshow.dispatch.security.LoginUserHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 管理端登录鉴权服务：校验账号密码（BCrypt），签发 JWT。
 */
@Service
public class AuthService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public AuthService(AdminUserRepository adminUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       JwtProperties jwtProperties,
                       LoginAttemptLimiter loginAttemptLimiter) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.jwtProperties = jwtProperties;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    public LoginResponse login(LoginRequest request, String clientIp) {
        if (request == null || !hasText(request.username()) || !hasText(request.password())) {
            throw new BusinessException(400, "用户名和密码不能为空");
        }

        String username = request.username().trim();
        String attemptKey = attemptKey(username, clientIp);
        long waitSeconds = loginAttemptLimiter.secondsUntilUnlock(attemptKey);
        if (waitSeconds > 0) {
            // 429 沿用统一信封（HTTP 200 + body.code），与登录失败 401 的口径一致
            throw new BusinessException(429, "密码错误次数过多，请 " + ((waitSeconds + 59) / 60) + " 分钟后再试");
        }

        // 账号不存在与密码错误返回相同提示，避免被枚举用户名；两种失败都计入限流
        AdminUser user = adminUserRepository.findByUsername(username).orElse(null);
        if (user == null) {
            loginAttemptLimiter.recordFailure(attemptKey);
            throw new BusinessException(401, "用户名或密码错误");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptLimiter.recordFailure(attemptKey);
            throw new BusinessException(401, "用户名或密码错误");
        }

        if (user.getEnabled() == null || user.getEnabled() != 1) {
            throw new BusinessException(403, "账号已停用，请联系管理员");
        }

        loginAttemptLimiter.clear(attemptKey);
        adminUserRepository.updateLastLoginAt(user.getId());

        LoginUser loginUser = new LoginUser(
                user.getId(), user.getUsername(), user.getRealName(), user.getRole());
        String token = jwtUtil.generateToken(loginUser);
        AdminUserVO info = new AdminUserVO(
                user.getId(), user.getUsername(), user.getRealName(), user.getRole());
        return new LoginResponse(token, "Bearer", jwtProperties.getExpireMinutes(), info);
    }

    /**
     * 限流桶 key：用户名 + 客户端 IP。
     *
     * <p>只用用户名 → 别人攻击某账号会把该账号真用户一起锁死；只用 IP → 共用出口 IP 的多个
     * 用户互相影响。两者拼接是可用性与防护的折中，且用户名统一小写避免大小写绕过。
     */
    private String attemptKey(String username, String clientIp) {
        String ip = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
        return username.toLowerCase() + "|" + ip;
    }

    /** 从请求期上下文取当前登录人（由拦截器保证已填充）。 */
    public AdminUserVO currentUser() {
        LoginUser user = LoginUserHolder.get();
        if (user == null) {
            throw new UnauthorizedException("未登录或登录已失效，请重新登录");
        }
        return new AdminUserVO(
                user.getAdminId(), user.getUsername(), user.getRealName(), user.getRole());
    }

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
