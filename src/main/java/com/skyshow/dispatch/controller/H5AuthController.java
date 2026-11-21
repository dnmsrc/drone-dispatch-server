package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.config.SmsProperties;
import com.skyshow.dispatch.config.WechatProperties;
import com.skyshow.dispatch.dto.h5.H5CapabilitiesResponse;
import com.skyshow.dispatch.dto.h5.H5CodeRequest;
import com.skyshow.dispatch.dto.h5.H5LoginResponse;
import com.skyshow.dispatch.dto.h5.H5MeResponse;
import com.skyshow.dispatch.dto.h5.H5SmsCodeRequest;
import com.skyshow.dispatch.dto.h5.H5SmsCodeResponse;
import com.skyshow.dispatch.dto.h5.H5SmsLoginRequest;
import com.skyshow.dispatch.service.H5AuthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * H5 用户端鉴权接口（统一 /api/h5 前缀，与管理端 /api/auth 零冲突）。
 *
 * <p>四个匿名接口（capabilities / wechat-login / sms/code / sms/login）在 WebMvcConfig 的
 * H5AuthInterceptor 白名单内；本控制器的 /me 需要 H5 用户令牌。
 *
 * <p>请求体用 {@code required = false}：H5 的 axios/uni.request 在某些场景会发空体，
 * 直接按缺参处理比抛反序列化 400 更贴近前端契约（缺 code 时返回 40001）。
 */
@RestController
@RequestMapping("/api/h5/auth")
public class H5AuthController {

    private final H5AuthService h5AuthService;
    private final WechatProperties wechatProperties;
    private final SmsProperties smsProperties;

    public H5AuthController(H5AuthService h5AuthService,
                            WechatProperties wechatProperties,
                            SmsProperties smsProperties) {
        this.h5AuthService = h5AuthService;
        this.wechatProperties = wechatProperties;
        this.smsProperties = smsProperties;
    }

    /**
     * 登录能力探测（匿名）：{@code { wechat, smsDemo }}。
     *
     * <p>前端登录页与 {@code npm run wx-doctor} 都靠它判断「这台后端能用哪条通道」，
     * 免得文档上写着「后端要开微信」、实际没开，前端还傻乎乎地展示授权按钮。
     */
    @GetMapping("/capabilities")
    public Result<H5CapabilitiesResponse> capabilities() {
        return Result.success(
                new H5CapabilitiesResponse(wechatProperties.isConfigured(), smsProperties.isDemoExpose()));
    }

    /** 微信网页授权登录：{@code { code }} → {@code { token, user, merged }}（匿名）。 */
    @PostMapping("/wechat-login")
    public Result<H5LoginResponse> wechatLogin(@RequestBody(required = false) H5CodeRequest body) {
        return Result.success(h5AuthService.wechatLogin(body));
    }

    /** 发送短信验证码（演示通道，匿名）：{@code { phone }} → {@code { ttl, demoCode }}。 */
    @PostMapping("/sms/code")
    public Result<H5SmsCodeResponse> sendSmsCode(@RequestBody(required = false) H5SmsCodeRequest body) {
        return Result.success(h5AuthService.sendSmsCode(body));
    }

    /** 手机号验证码登录（演示通道，匿名）：{@code { phone, code }} → {@code { token, user, merged }}。 */
    @PostMapping("/sms/login")
    public Result<H5LoginResponse> smsLogin(@RequestBody(required = false) H5SmsLoginRequest body) {
        return Result.success(h5AuthService.smsLogin(body));
    }

    /** 刷新登录态（需 H5 用户令牌）→ {@code { user }}。 */
    @GetMapping("/me")
    public Result<H5MeResponse> me() {
        return Result.success(h5AuthService.me());
    }
}