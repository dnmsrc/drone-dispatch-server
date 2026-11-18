package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.AdminUserInfo;
import com.skyshow.dispatch.dto.LoginRequest;
import com.skyshow.dispatch.dto.LoginResponse;
import com.skyshow.dispatch.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 鉴权接口。登录在拦截器白名单内可匿名访问；/me 需携带有效 token。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 账号密码登录，成功返回 JWT。失败按「账号 + IP」计入限流桶。 */
    @PostMapping("/login")
    public Result<LoginResponse> login(HttpServletRequest request,
                                       @RequestBody LoginRequest body) {
        return Result.success(authService.login(body, resolveClientIp(request)));
    }

    /** 查询当前登录人信息（前端刷新页面后恢复登录态用）。 */
    @GetMapping("/me")
    public Result<AdminUserInfo> me() {
        return Result.success(authService.currentUser());
    }

    /**
     * 取调用方 IP 用于登录失败限流（不参与鉴权）。
     *
     * <p>优先 {@code X-Forwarded-For} 第一段（经反向代理部署时才是真实客户端），其次
     * {@code X-Real-IP}，最后 socket 地址。注意这些头可被直连客户端伪造，因此只用于限流，
     * 不能作为权限依据；部署时应在网关层覆盖写这两个头。
     */
    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}