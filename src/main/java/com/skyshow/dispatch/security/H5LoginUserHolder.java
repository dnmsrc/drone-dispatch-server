package com.skyshow.dispatch.security;

/**
 * 用户端（H5）当前登录人的线程级上下文。
 *
 * <p>与管理端的 {@link LoginUserHolder} 是两个独立的 ThreadLocal：两套身份域不共用容器，
 * 避免「H5 请求里读到管理员身份」或反过来的串号。拦截器 preHandle 写入、
 * afterCompletion 必须 {@link #clear} 清理——Tomcat 线程池化复用，残留会让下一个请求
 * 读到上一个人的身份（越权风险）。
 */
public final class H5LoginUserHolder {

    private static final ThreadLocal<H5LoginUser> HOLDER = new ThreadLocal<>();

    private H5LoginUserHolder() {
    }

    public static void set(H5LoginUser user) {
        HOLDER.set(user);
    }

    public static H5LoginUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
