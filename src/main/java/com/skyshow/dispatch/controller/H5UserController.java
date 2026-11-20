package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.h5.H5BindPhoneRequest;
import com.skyshow.dispatch.dto.h5.H5BindResult;
import com.skyshow.dispatch.dto.h5.H5CodeRequest;
import com.skyshow.dispatch.dto.h5.H5ProfileVO;
import com.skyshow.dispatch.service.H5AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * H5 用户资料与身份绑定接口（统一 /api/h5 前缀）。
 *
 * <p>全部接口都要求 H5 用户令牌（由 H5AuthInterceptor 校验并写入当前用户上下文），
 * 管理端令牌在此一律被拒（body.code=40100）。
 *
 * <p>身份绑定会触发账号合并：返回的 {@code user} 是合并后的账号（id 可能换成目标账号），
 * 前端需要整体替换本地 user，见 docs/账号合并契约.md。
 */
@RestController
@RequestMapping("/api/h5/user")
public class H5UserController {

    private final H5AuthService h5AuthService;

    public H5UserController(H5AuthService h5AuthService) {
        this.h5AuthService = h5AuthService;
    }

    /**
     * 拉取并回填微信昵称头像（snsapi_userinfo 授权）：
     * {@code { code }} → {@code { nickname, avatar, openid }}。
     */
    @PostMapping("/wechat-profile")
    public Result<H5ProfileVO> wechatProfile(@RequestBody(required = false) H5CodeRequest body) {
        return Result.success(h5AuthService.updateWechatProfile(body));
    }

    /**
     * 绑定手机号：{@code { phone, code }} → {@code { user, merged, movedOrders }}。
     *
     * <p>该手机号已被另一个账号占用时以那个账号为目标合并（当前账号变影子账号、订单改挂）；
     * 当前账号已有别的手机号 → 40005；同号重复绑定 → 幂等返回 merged=false。
     */
    @PostMapping("/bind-phone")
    public Result<H5BindResult> bindPhone(@RequestBody(required = false) H5BindPhoneRequest body) {
        return Result.success(h5AuthService.bindPhone(body));
    }

    /**
     * 绑定微信：{@code { code }} → {@code { user, merged, movedOrders }}。
     *
     * <p>该 openid 已被另一个账号占用 → 以那个账号为目标合并；
     * 当前账号已绑别的微信 → 40006；同号重复绑定 → 幂等返回 merged=false。
     */
    @PostMapping("/bind-wechat")
    public Result<H5BindResult> bindWechat(@RequestBody(required = false) H5CodeRequest body) {
        return Result.success(h5AuthService.bindWechat(body));
    }
}
