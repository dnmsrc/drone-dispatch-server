package com.skyshow.dispatch.dto.h5;

/**
 * H5 保存申请单草稿的请求体：{@code { "payload": "<JSON 文本>" }}。
 *
 * <p>{@code payload} 是<b>字符串</b>不是 JSON 对象 —— 前端发的是 {@code JSON.stringify(整份草稿)}，
 * 服务端只做原样存取。若这里声明成对象/Map，Jackson 会把草稿解析成树再序列化回去，
 * 一是有字段丢失（null 值、数字精度、键顺序）的风险，二是等于服务端开始"懂"草稿结构，
 * 违背「结构随 H5 迭代演进、后端不解读」的约定。
 *
 * <p><b>为什么声明成 {@code Object} 而不是 {@code String}：</b>
 * Jackson 对 {@code String} 目标是宽松的 —— {@code {"payload":123}} 会被静默转成
 * 字符串 {@code "123"} 然后保存成功。那一刻用户的有效草稿被覆盖成一段非法 JSON，
 * 下次恢复时 {@code JSON.parse("123")} 得到数字、H5 判定「不是对象」直接放弃恢复，
 * 表现为「草稿莫名其妙没了」且服务端无任何报错。声明成 {@code Object} 才能看到
 * 原始类型，由 Service 严格拒绝非字符串（信封类型错误属协议层，与「不解读草稿内容」不冲突）。
 */
public record H5ApplyDraftSaveRequest(Object payload) {
}