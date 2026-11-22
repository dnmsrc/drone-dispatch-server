package com.skyshow.dispatch.entity;

import java.time.LocalDateTime;

/**
 * H5 申请单草稿，对应表 apply_draft（每用户一行，user_id 唯一）。
 *
 * <p>{@code payload} 是申请单全量状态的 JSON <b>文本</b>，服务端原样存取、不解读：
 * 草稿结构随 H5 页面迭代演进（场地、规模、判定单、报价快照、确认留痕……），
 * 在服务端复刻这套结构等于每加一个步骤就要改一次表。
 *
 * <p>无软删：草稿不是业务留痕，用户主动放弃时直接 DELETE。
 */
public class ApplyDraft {
    private Long id;
    /** 所属用户 → users.id */
    private Long userId;
    /** 草稿 JSON 文本（含价目快照） */
    private String payload;
    private LocalDateTime createdAt;
    /** 最后保存时间，由 MySQL 的 ON UPDATE CURRENT_TIMESTAMP 维护 */
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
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
}