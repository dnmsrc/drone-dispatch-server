package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BizException;
import com.skyshow.dispatch.common.InputLimits;
import com.skyshow.dispatch.dto.venue.VenueCreateRequest;
import com.skyshow.dispatch.dto.venue.VenueUpdateRequest;
import com.skyshow.dispatch.entity.Venue;
import com.skyshow.dispatch.repository.VenueRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/** 场地业务服务：目前只透传查询，后续业务规则在此扩展。 */
@Service
public class VenueService {

    /** 合法经纬度范围（WGS84）：超出即视为地图选点 / 地址解析异常，不能入库 */
    private static final BigDecimal LNG_MIN = new BigDecimal("-180");
    private static final BigDecimal LNG_MAX = new BigDecimal("180");
    private static final BigDecimal LAT_MIN = new BigDecimal("-90");
    private static final BigDecimal LAT_MAX = new BigDecimal("90");

    private final VenueRepository venueRepository;

    public VenueService(VenueRepository venueRepository) {
        this.venueRepository = venueRepository;
    }

    /** 查询全部未删除的场地列表（含停用态）；仅过滤软删数据，启用与否交由前端展示 */
    public List<Venue> listVenues() {
        return venueRepository.findAllVenues();
    }

    /** 新增场地：校验入参 → DTO 转实体 → 交给 Repository 落库 */
    public void createVenue(VenueCreateRequest request) {
        // 1. 业务校验：名称必填（≤100 字）、地址选填（≤200 字）——长度对齐 DB 列宽，
        //    否则超长输入会先撞 MySQL 的 Data too long 再兜成 500；
        //    经纬度由前端地图选点保证（范围校验见 validateCoordinates）
        String name = InputLimits.require(request.name(), InputLimits.VENUE_NAME, "场地名称");
        String address = InputLimits.optional(request.address(), InputLimits.VENUE_ADDRESS, "详细地址");
        validateCoordinates(request.lng(), request.lat());

        // 2. DTO（4 格申请表）→ Venue 实体（10 格档案）
        Venue venue = new Venue();
        venue.setName(name);
        venue.setAddress(address);
        venue.setLng(request.lng());
        venue.setLat(request.lat());
        // enabled 随新增表单的开关提交；不传时兜底为启用（对齐前端开关默认打开）
        boolean enabledOnCreate = request.enabled() == null || request.enabled();
        venue.setEnabled(toEnabledFlag(enabledOnCreate));

        // 3. 交给数据访问层落库
        venueRepository.insert(venue);
    }

    /** 查询单个场地详情；不存在或已删除统一按 404 抛出 */
    public Venue getVenueDetail(Long id) {
        return venueRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "场地不存在或已删除"));
    }

    /** 修改场地：先确认存在，再校验入参并把 DTO 搬上已受管的实体，最后落库 */
    public void updateVenue(Long id, VenueUpdateRequest request) {
        // 1. 存在性校验：id 不存在 / 已软删都拦下，避免静默更新 0 行
        Venue venue = venueRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "场地不存在或已删除"));

        // 2. 业务校验，规则与新增保持一致（长度对齐 DB 列宽）
        String name = InputLimits.require(request.name(), InputLimits.VENUE_NAME, "场地名称");
        String address = InputLimits.optional(request.address(), InputLimits.VENUE_ADDRESS, "详细地址");
        validateCoordinates(request.lng(), request.lat());
        // 编辑表单的启用开关必传：缺失即视为非法请求，避免把启用态静默置空
        if (request.enabled() == null) {
            throw new BizException(400, "启用状态不能为空");
        }

        // 3. 在查出来的实体上改字段；id、时间戳等保持原值不动，enabled 随表单开关更新
        venue.setName(name);
        venue.setAddress(address);
        venue.setLng(request.lng());
        venue.setLat(request.lat());
        venue.setEnabled(toEnabledFlag(request.enabled()));

        // 4. 落库
        venueRepository.update(venue);
    }

    /** 软删除场地：不存在 / 已删除返回 404，成功无返回体 */
    public void deleteVenue(Long id) {
        venueRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "场地不存在或已删除"));
        venueRepository.softDeleteById(id);
    }

    /**
     * 经纬度校验：要么同时留空（未定位），要么同时有值且在合法范围内。
     *
     * <p>此前只要 JSON 类型对就能入库，(999,999) 这类坐标会让 H5 地图与导航直接跑飞。
     * 注意前端空值处理：现在前端用 {@code Number(form.lng)}，空串会变 0，从而落成 (0,0)——
     * (0,0) 本身合法但语义是「几内亚湾」，前端应改为空值传 null（见测试报告 BE-07 建议）。
     */
    private void validateCoordinates(BigDecimal lng, BigDecimal lat) {
        if (lng == null && lat == null) {
            return;
        }
        if (lng == null || lat == null) {
            throw new BizException(400, "经度和纬度需同时填写或同时留空");
        }
        if (lng.compareTo(LNG_MIN) < 0 || lng.compareTo(LNG_MAX) > 0) {
            throw new BizException(400, "经度需在 -180 ~ 180 之间（当前 " + lng.toPlainString() + "）");
        }
        if (lat.compareTo(LAT_MIN) < 0 || lat.compareTo(LAT_MAX) > 0) {
            throw new BizException(400, "纬度需在 -90 ~ 90 之间（当前 " + lat.toPlainString() + "）");
        }
    }

    /** 前端布尔开关 → 数据库 TINYINT 启用标记：true=1 启用 / false=0 停用，转换规则全类收口于此 */
    private Integer toEnabledFlag(boolean enabled) {
        return enabled ? 1 : 0;
    }
}