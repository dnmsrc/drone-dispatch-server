package com.skyshow.dispatch.security;

/**
 * 用户端（H5）登录成功后写入线程上下文的当前用户快照。
 *
 * <p>与 {@link LoginUser}（管理端）刻意分开：两者 subject 都只是数据库自增 id，但分属
 * {@code users} 与 {@code admin_users} 两张表。<b>绝不能让同一套上下文承载两种身份</b>，
 * 否则业务层拿到的「当前用户 id」会分不清是哪个域，一旦 id 撞号就是越权。
 *
 * <p>字段全部 final，构造后不可变。身份位为空时由拦截器统一归一成空串（null 不往下游传）。
 */
public class H5LoginUser {

    private final Long userId;
    private final String nickname;
    private final String avatar;
    private final String phone;
    private final String openid;

    public H5LoginUser(Long userId, String nickname, String avatar, String phone, String openid) {
        this.userId = userId;
        this.nickname = nickname;
        this.avatar = avatar;
        this.phone = phone;
        this.openid = openid;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public String getPhone() {
        return phone;
    }

    public String getOpenid() {
        return openid;
    }

    /** 头像非空即视为「微信昵称头像已拿到」（H5 契约的 profileReady 口径）。 */
    public boolean isProfileReady() {
        return avatar != null && !avatar.isBlank();
    }
}
