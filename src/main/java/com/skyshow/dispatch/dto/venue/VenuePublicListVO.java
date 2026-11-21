package com.skyshow.dispatch.dto.venue;

import java.util.List;

/**
 * H5 场地列表信封：{@code { venues: [...] }}。
 *
 * <p>为什么不直接返回数组：原型 mock 的 {@code /venues} 就是这个形状，H5 的适配层
 * （{@code services/backend.ts}）按「路径一一对应 + 形状不变」设计，直通即可；
 * 包一层也便于以后加 {@code total}、{@code updatedAt} 之类的元信息而不破坏契约。
 */
public record VenuePublicListVO(List<VenuePublicVO> venues) {
}