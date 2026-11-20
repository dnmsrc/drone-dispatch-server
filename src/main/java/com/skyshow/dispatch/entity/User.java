package com.skyshow.dispatch.entity;

import java.time.LocalDateTime;

/**
 * C 端用户，对应表 users。
 *
 * <p>关键设计：{@code openid}（微信身份）与 {@code phone}（手机号身份）是<b>同一行账号上的
 * 两个身份位</b>，不是两条账号。因此两者的登录通道（微信授权 / 短信验证码）最终都落到这一张表，
 * 且每个身份位最多挂在一个账号上（openid 有唯一索引，phone 由应用层加锁保证）。
 *
 * <p>{@code mergedInto} 是账号合并的留痕：被并掉的账号不物理删除，而是把身份位迁给主账号、
 * 自身标记 {@code mergedInto} 成为影子账号（详见 docs/账号合并契约.md）。影子账号的
 * openid / phone 会被置 NULL，所以按 openid / phone 登录自然命中主账号。
 */
public class User {

    private Long id;
    /** 微信 openid，未绑定时为 null。 */
    private String openid;
    private String nickname;
    private String avatar;
    /** 手机号，未绑定时为 null（真实系统应加密存储）。 */
    private String phone;
    /** 0 未知 / 1 男 / 2 女。 */
    private Integer gender;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 软删除：0 正常 / 1 已删。 */
    private Integer deleted;
    private LocalDateTime deletedAt;
    /** 被并入的主账号 users.id；null 表示正常账号，非 null 表示影子账号。 */
    private Long mergedInto;
    private LocalDateTime mergedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOpenid() {
        return openid;
    }

    public void setOpenid(String openid) {
        this.openid = openid;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Integer getGender() {
        return gender;
    }

    public void setGender(Integer gender) {
        this.gender = gender;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Integer getDeleted() {
        return deleted;
    }

    public void setDeleted(Integer deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }

    public Long getMergedInto() {
        return mergedInto;
    }

    public void setMergedInto(Long mergedInto) {
        this.mergedInto = mergedInto;
    }

    public LocalDateTime getMergedAt() {
        return mergedAt;
    }

    public void setMergedAt(LocalDateTime mergedAt) {
        this.mergedAt = mergedAt;
    }
}
