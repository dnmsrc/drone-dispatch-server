package com.skyshow.dispatch.common;

import java.util.Set;

/**
 * 场地档案枚举白名单与取值约束。
 *
 * <p><b>为什么要在代码里再写一份白名单，而不是只查字典表：</b>
 * 这三个值会被 H5 引擎按字符串常量直接比较（{@code venue.airspace === 'fit'}、
 * {@code venue.permit === 'GRANTED'}），存进一个拼错的值不会报错，只会在判定单与报价里
 * 静默走错分支 —— 那是最难排查的一类错。字典表负责管理端下拉展示，代码侧必须有一道
 * 不依赖「字典是否已灌库」的硬校验：线上先发代码、后跑 seed 的窗口期里，字典可能还是空的。
 *
 * <p><b>与 db/seed-dict.sql 的一致性：</b>本类的集合必须与字典
 * {@code venue_city} / {@code venue_airspace} / {@code venue_permit} 的条目完全一致。
 * 改动任一处都要同步另一处，验证脚本 docs/测试/scripts/backend/verify-venues-api.sh
 * 会把「接口接受的枚举值」与「字典条目」做一次对照。
 */
public final class VenueCodes {

    private VenueCodes() {
    }

    /**
     * 空域性质：适飞 / 管制（对应字典 venue_airspace）。
     *
     * <p>2026-11 按《docs/枚举与编码规范.md》统一为全大写：此前是原型沿用的
     * {@code fit} / {@code controlled}，与同批 {@code GRANTED} / {@code KM} 大小写混用。
     * 改动的外部成本在 H5：原型引擎硬编码 {@code === 'fit'}，适配层必须加值映射。
     */
    public static final String AIRSPACE_FIT = "FIT";
    public static final String AIRSPACE_CONTROLLED = "CONTROLLED";
    public static final Set<String> AIRSPACES = Set.of(AIRSPACE_FIT, AIRSPACE_CONTROLLED);

    /** 场地管理方许可状态（对应字典 venue_permit）；未填写按 NONE 处理，判定单为不通过 */
    public static final String PERMIT_GRANTED = "GRANTED";
    public static final String PERMIT_PENDING = "PENDING";
    public static final String PERMIT_NONE = "NONE";
    public static final Set<String> PERMITS = Set.of(PERMIT_GRANTED, PERMIT_PENDING, PERMIT_NONE);

    /**
     * 城市编码（对应字典 venue_city）。
     *
     * <p>注意与 H5 场地对接文档的差异：文档只列了 6 个城市，但原型 policy.js 的 CITIES
     * 实际有 8 个（多出 QJ 曲靖、YX 玉溪，两者都有完整政策与审批档期数据）。
     * 这里按原型收全 8 个，否则在曲靖 / 玉溪建场地会被 400 挡在门外。
     */
    public static final Set<String> CITIES =
            Set.of("KM", "BS", "LC", "QJ", "YX", "DL", "LJ", "BN");

    /**
     * 档案数据来源类型（对应字典 venue_source_type）。
     *
     * <p>它不参与判定，只回答「这份档案凭什么算数」。分层含义：只有 {@link #SOURCE_SURVEY}
     * 与 {@link #SOURCE_OFFLINE_PERMIT} 拿到的是场地自身的实测/许可材料，
     * 其余三种（POI / GOV_DOC / STRATEGY）拿到的是点位或政策，不能支撑「出确定结论」。
     */
    public static final String SOURCE_SURVEY = "SURVEY";
    public static final String SOURCE_GOV_DOC = "GOV_DOC";
    public static final String SOURCE_OFFLINE_PERMIT = "OFFLINE_PERMIT";
    public static final String SOURCE_POI = "POI";
    public static final String SOURCE_STRATEGY = "STRATEGY";
    public static final Set<String> SOURCE_TYPES = Set.of(
            SOURCE_SURVEY, SOURCE_GOV_DOC, SOURCE_OFFLINE_PERMIT, SOURCE_POI, SOURCE_STRATEGY);
}