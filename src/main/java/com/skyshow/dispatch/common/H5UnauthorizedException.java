package com.skyshow.dispatch.common;

/**
 * 用户端（H5）未认证 / 登录失效异常。
 *
 * <p>为什么不直接用 {@link UnauthorizedException}：管理端与用户端是两套互不相通的身份域，
 * 前端契约也不同——
 * <ul>
 *   <li>管理端：HTTP 401 + body.code = 401（web 端历史契约）；</li>
 *   <li>H5：HTTP 401 + body.code = 40100（H5 前端 request.ts 明确按 40100 清登录态、跳登录页）。</li>
 * </ul>
 * 用子类把两者分开，由 GlobalExceptionHandler 分别映射，改一端不会串到另一端。
 *
 * <p>传输层仍返回真实 HTTP 401（与 UnauthorizedException 一致）：这样标准 HTTP 客户端、
 * 网关与监控看到的是「未认证」，而业务结论仍以 body.code 为准。
 */
public class H5UnauthorizedException extends UnauthorizedException {

    /** H5 前端约定的「未登录 / 登录失效」业务码。 */
    public static final int CODE_H5_UNAUTHORIZED = 40100;

    public H5UnauthorizedException(String message) {
        super(message);
    }
}
