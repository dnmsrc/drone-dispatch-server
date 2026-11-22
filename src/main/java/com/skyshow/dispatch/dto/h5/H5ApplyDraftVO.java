package com.skyshow.dispatch.dto.h5;

/**
 * H5 读取申请单草稿的响应：{@code { payload, updatedAt }}。
 *
 * <p>{@code updatedAt} 是「最后保存时间」，格式 {@code yyyy-MM-dd HH:mm:ss}（与 H5 文档示例一致）。
 * 这只是展示辅助，H5 的恢复判断只看 {@code payload} 非空；该字段不参与任何逻辑。
 * 无草稿时整个 data 为 null，前端保留本地草稿。
 */
public record H5ApplyDraftVO(String payload, String updatedAt) {
}