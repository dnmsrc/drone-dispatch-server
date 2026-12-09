package com.skyshow.dispatch.common;

/**
 * 请求字段长度上限：统一对齐数据库列宽（VARCHAR），把「绕过前端 maxlength 直调接口」的超长输入
 * 挡在 400，而不是让 MySQL 抛 Data too long 后兜底成 500「系统繁忙」。
 *
 * <p>口径：按字符数比较（utf8mb4 下 VARCHAR(n) 计字符），先去首尾空白。前端控件上的长度限制
 * 只是体验兜底，服务端校验才是数据边界。
 */
public final class InputLimits {

    private InputLimits() {
    }

    /* ── venues ── */
    /** 场地名称：venues.name VARCHAR(100) */
    public static final int VENUE_NAME = 100;
    /** 详细地址：venues.address VARCHAR(200) */
    public static final int VENUE_ADDRESS = 200;
    /** 供电条件：venues.power VARCHAR(64) */
    public static final int VENUE_POWER = 64;
    /** 场地档案备注：venues.note VARCHAR(255) */
    public static final int VENUE_NOTE = 255;
    /** 档案来源引用（文号/报告号/许可号）：venues.source_ref VARCHAR(200) */
    public static final int VENUE_SOURCE_REF = 200;

    /* ── schedule_days ── */
    /** 单日说明：schedule_days.note VARCHAR(100) */
    public static final int SCHEDULE_NOTE = 100;

    /* ── sys_dict / sys_dict_item ── */
    /** sys_dict.dict_name VARCHAR(32) */
    public static final int DICT_NAME = 32;
    /** sys_dict.remark VARCHAR(255) */
    public static final int DICT_REMARK = 255;
    /** sys_dict_item.item_key VARCHAR(32) */
    public static final int DICT_ITEM_KEY = 32;
    /** sys_dict_item.item_label VARCHAR(64) */
    public static final int DICT_ITEM_LABEL = 64;

    /* ── pricing_rule ── */
    /** pricing_rule.item_key VARCHAR(32) */
    public static final int PRICING_ITEM_KEY = 32;
    /** pricing_rule.item_label VARCHAR(64) */
    public static final int PRICING_ITEM_LABEL = 64;

    /** pricing_rule.extra / sys_dict_item.extra 同为 VARCHAR(255) */
    public static final int EXTRA = 255;

    /* ── apply_draft ── */
    /**
     * H5 申请单草稿 JSON 文本上限：262144 字符（256KB）。
     *
     * <p>列本身是 MEDIUMTEXT（约 16MB），这个上限故意远低于列宽：
     * 草稿是「申请单全量状态镜像」，正常只有几 KB（实测滇池一单含价目快照约 3KB）；
     * 放到列宽级别的唯一后果是有人拿这个口子当文件存储，之后每次 GET 都把 16MB 读进内存。
     * 256KB 留足余量（照片凭证等二进制不应进草稿，走 order_media）。
     */
    public static final int APPLY_DRAFT_PAYLOAD = 262_144;

    /**
     * 必填字段：去空白后不能为空且不超过 {@code max} 字符，否则 400。
     *
     * @return 去空白后的值（可直接落库）
     */
    public static String require(String value, int max, String field) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            throw new BusinessException(400, "请填写" + field);
        }
        if (v.length() > max) {
            throw new BusinessException(400, field + "不能超过 " + max + " 个字符（当前 " + v.length() + " 个）");
        }
        return v;
    }

    /**
     * 选填字段：null / 空白统一归一空串，超长 400。
     *
     * @return 去空白后的值（可直接落库，空串表达「未填写」）
     */
    public static String optional(String value, int max, String field) {
        String v = value == null ? "" : value.trim();
        if (v.length() > max) {
            throw new BusinessException(400, field + "不能超过 " + max + " 个字符（当前 " + v.length() + " 个）");
        }
        return v;
    }
}