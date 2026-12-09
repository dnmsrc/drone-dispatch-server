package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.venue.VenueAdminVO;
import com.skyshow.dispatch.dto.venue.VenueCreateRequest;
import com.skyshow.dispatch.dto.venue.VenueEnabledRequest;
import com.skyshow.dispatch.dto.venue.VenueUpdateRequest;
import com.skyshow.dispatch.service.VenueService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 场地接口：对外提供未删除场地列表（含启用/停用）。 */
@RestController
@RequestMapping("/api/venues")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    /** 查询全部未删除的场地列表（含启用/停用，停用态前端以 enabled 标记区分） */
    @GetMapping
    public Result<List<VenueAdminVO>> list() {
        return Result.success(venueService.listVenues());
    }

    /** 新增场地 */
    @PostMapping
    public Result<Void> create(@RequestBody VenueCreateRequest request) {
        venueService.createVenue(request);
        return Result.success(null);
    }

    /** 查询单个场地详情；{id} 是路径变量，由 @PathVariable 取出 */
    @GetMapping("/{id}")
    public Result<VenueAdminVO> detail(@PathVariable Long id) {
        return Result.success(venueService.getVenueDetail(id));
    }

    /** 修改场地：PUT /api/venues/5，id 走路径，新值走请求体 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id,
                               @RequestBody VenueUpdateRequest request) {
        venueService.updateVenue(id, request);
        return Result.success(null);
    }

    /** 软删除场地：数据保留，仅把 deleted 置 1 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        venueService.deleteVenue(id);
        return Result.success(null);
    }

    /**
     * 只切启用/停用：{@code PUT /api/venues/5/enabled}，请求体 {@code {"enabled":false}}。
     *
     * <p>管理端改为「档案字段只读、只保留启用开关」后专用。不能复用 {@code PUT /{id}} ——
     * 那个接口的 name 与 enabled 都是必填，只发 enabled 会 400「请填写场地名称」。
     */
    @PutMapping("/{id}/enabled")
    public Result<Void> updateEnabled(@PathVariable Long id,
                                      @RequestBody VenueEnabledRequest request) {
        venueService.updateEnabled(id, request.enabled());
        return Result.success(null);
    }

}
