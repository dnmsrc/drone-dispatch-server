package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.venue.VenuePublicListVO;
import com.skyshow.dispatch.service.VenueService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * H5 用户端场地接口（统一 /api/h5 前缀）。
 *
 * <p><b>为什么另开一个路径，而不是把 {@code GET /api/venues} 放开成匿名：</b>
 * 管理端的场地接口会返回停用项、软删标记与时间戳，那是后台维护视角；
 * 用户端要的是「可选的、可用来算价的档案」。两个视角的过滤条件与出参形状都不同，
 * 混在一个接口上迟早会因为「后台要看停用项」而把停用场地漏给用户。
 *
 * <p>匿名可读（白名单见 WebMvcConfig）：场地清单和报价规则、档期一样属于公开信息，
 * 登录之前就得能浏览 —— H5 的场地页在未登录时也要渲染列表。
 */
@RestController
@RequestMapping("/api/h5/venues")
public class H5VenueController {

    private final VenueService venueService;

    public H5VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    /**
     * 拉取可预约场地清单：{@code { venues: [...] }}。
     *
     * <p>只返回 {@code deleted=0 AND enabled=1}；出参里不含 enabled/deleted/时间戳，
     * 布尔字段是 true/false，数值缺省保留 null（表示未实测），并带 {@code profileLevel}。
     */
    @GetMapping
    public Result<VenuePublicListVO> list() {
        return Result.success(venueService.listPublicVenues());
    }
}