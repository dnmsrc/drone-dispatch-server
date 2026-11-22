package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.H5UnauthorizedException;
import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.h5.H5ApplyDraftSaveRequest;
import com.skyshow.dispatch.dto.h5.H5ApplyDraftVO;
import com.skyshow.dispatch.security.H5LoginUser;
import com.skyshow.dispatch.security.H5LoginUserHolder;
import com.skyshow.dispatch.service.ApplyDraftService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * H5 申请单草稿接口（统一 /api/h5 前缀）：登录用户「跨设备续填」的唯一直源。
 *
 * <p><b>三个接口都要求登录</b>，故意<b>不进</b> WebMvcConfig 的 H5 匿名白名单：
 * 草稿属于个人数据，匿名可读写等于任何人都能用任意 id 覆盖别人的草稿。
 * 身份只来自令牌（{@link H5LoginUserHolder}），<b>不从请求参数/请求体取 userId</b> ——
 * 一取就有越权面。管理端令牌在此被 H5AuthInterceptor 拒绝（body.code=40100）。
 *
 * <p>设计口径（与 H5 {@code src/store/index.ts} 的 persist/restore/reset 对齐）：
 * <ul>
 *   <li>PUT 覆盖式：每用户最多一份，整份替换、不做字段合并；H5 以 800ms 节流高频调用；</li>
 *   <li>GET 无草稿时 data 返回 {@code null}，H5 据此保留本地草稿，<b>这不是错误</b>；</li>
 *   <li>DELETE 幂等：没有草稿也返回成功，H5 在「重新申请 / 退出登录 / 首页开新单」时调用。</li>
 * </ul>
 *
 * <p>响应信封沿用工程统一格式 {@code { code: 200, message, data }}（H5 的 request.ts 已把
 * 200 归一成它内部的 0），不额外改造。
 */
@RestController
@RequestMapping("/api/h5/apply-draft")
public class H5ApplyDraftController {

    private final ApplyDraftService applyDraftService;

    public H5ApplyDraftController(ApplyDraftService applyDraftService) {
        this.applyDraftService = applyDraftService;
    }

    /**
     * 保存（覆盖）当前用户的草稿：{@code { payload }} → {@code data: null}。
     *
     * <p>payload 为空 / 超 256KB → body.code=400。其余内容一律不解读。
     */
    @PutMapping
    public Result<Void> save(@RequestBody(required = false) H5ApplyDraftSaveRequest body) {
        applyDraftService.save(requireUserId(), body);
        return Result.success(null);
    }

    /**
     * 读当前用户的草稿：{@code data: { payload, updatedAt }}，无草稿时 {@code data: null}。
     */
    @GetMapping
    public Result<H5ApplyDraftVO> find() {
        return Result.success(applyDraftService.find(requireUserId()));
    }

    /**
     * 删除当前用户的草稿（幂等）：{@code data: null}。
     */
    @DeleteMapping
    public Result<Void> delete() {
        applyDraftService.delete(requireUserId());
        return Result.success(null);
    }

    /** 当前登录用户 id（由 H5AuthInterceptor 保证已写入上下文；为 null 属异常，按未登录处理） */
    private Long requireUserId() {
        H5LoginUser loginUser = H5LoginUserHolder.get();
        if (loginUser == null) {
            throw new H5UnauthorizedException("未登录或登录已失效，请重新登录");
        }
        return loginUser.getUserId();
    }
}