package com.skyshow.dispatch.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：所有 controller 抛出的异常都在这被接住，统一装进 Result 信封。
 *
 * <p>HTTP 状态口径（与测试报告 BE-06/BE-S9 对齐）：
 * <ul>
 *   <li>协议/路由级错误返回真实 HTTP 状态：未认证 401、路径不存在 404、方法不支持 405、
 *       内容类型不支持 415 —— 网关、监控和标准 HTTP 客户端要看这一层；</li>
 *   <li>业务/校验类错误沿用 HTTP 200 + body.code（body.code 才是业务结论），
 *       调用方必须按 body.code 判断。</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 业务异常：用异常自己携带的 code 和提示（HTTP 状态仍为 200，业务结果看 body.code）
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    // 未认证：方法级 @ResponseStatus 让 HTTP 状态真实返回 401（异常类上的同名注解在被
    // @ExceptionHandler 捕获后不生效，必须标在处理方法上），前端拦截器据此跳登录页
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ExceptionHandler(UnauthorizedException.class)
    public Result<Void> handleUnauthorized(UnauthorizedException e) {
        return Result.error(401, e.getMessage());
    }

    // H5 用户端未认证：传输层同样是 HTTP 401，但 body.code 用 H5 前端约定的 40100
    // （H5 的 request.ts 明确按 40100 清本地登录态并跳登录页，与管理端 401 口径分开互不影响）。
    // 注意这个方法必须比 handleUnauthorized 更具体，Spring 会按异常类型就近匹配：
    // H5UnauthorizedException 命中本方法，普通 UnauthorizedException 仍走上面那个。
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ExceptionHandler(H5UnauthorizedException.class)
    public Result<Void> handleH5Unauthorized(H5UnauthorizedException e) {
        return Result.error(H5UnauthorizedException.CODE_H5_UNAUTHORIZED, e.getMessage());
    }

    // 请求参数问题：缺参 / 类型不符（如 year=abc）属于调用方错误，返回 400 而不是兜底 500
    @ExceptionHandler({MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public Result<Void> handleBadRequest(Exception e) {
        return Result.error(400, "请求参数缺失或格式错误");
    }

    // 请求体问题：JSON 截断/非法、Content-Type 下发的结构不对、字段类型不匹配（如 lat:"abc"）
    // 都属调用方错误。此前落到兜底 500「系统繁忙」，调用方会误以为服务挂了、日志也被无效堆栈污染
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        return Result.error(400, "请求体格式错误，请检查 JSON 结构与字段类型");
    }

    // Content-Type 不支持：协议级错误，HTTP 与 body 都返回 415
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return Result.error(415, "不支持的请求内容类型，请使用 application/json");
    }

    // 路径不存在：HTTP 404 + body 404。提交 c844475 此前只改了 body.code，HTTP 仍是 200，
    // 网关/监控/标准客户端按 200 处理，契约名不副实（测试报告 BE-06）
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNotFound(NoResourceFoundException e) {
        return Result.error(404, "接口不存在");
    }

    // 方法不支持：HTTP 405 + body 405。该异常在 HandlerMapping 阶段抛出、早于登录拦截器，
    // 不处理会变成 500，调用方既拿不到 401 也拿不到 405
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return Result.error(405, "请求方法不支持");
    }

    // 兜底：所有没预料到的异常（如数据库连不上），统一 500；完整堆栈落日志便于排查
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpected(Exception e) {
        log.error("未预期的服务端异常，返回 500", e);
        return Result.error(500, "系统繁忙，请稍后再试");
    }
}
