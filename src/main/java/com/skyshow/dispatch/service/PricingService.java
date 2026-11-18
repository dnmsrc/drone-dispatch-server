package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BizException;
import com.skyshow.dispatch.common.ConfigKeys;
import com.skyshow.dispatch.common.InputLimits;
import com.skyshow.dispatch.dto.pricing.CustomFeeRequest;
import com.skyshow.dispatch.dto.pricing.CustomFeeVO;
import com.skyshow.dispatch.dto.pricing.GroupStatusVO;
import com.skyshow.dispatch.dto.pricing.GroupSwitchUpdateRequest;
import com.skyshow.dispatch.dto.pricing.PricingGroupSaveRequest;
import com.skyshow.dispatch.dto.pricing.PricingGroupVO;
import com.skyshow.dispatch.dto.pricing.PricingPublicVO;
import com.skyshow.dispatch.dto.pricing.PricingRuleUpdateRequest;
import com.skyshow.dispatch.dto.pricing.PricingRuleVO;
import com.skyshow.dispatch.dto.pricing.RefundRuleVO;
import com.skyshow.dispatch.entity.PricingRule;
import com.skyshow.dispatch.repository.PricingRuleRepository;
import com.skyshow.dispatch.repository.SysConfigRepository;
import com.skyshow.dispatch.security.LoginUser;
import com.skyshow.dispatch.security.LoginUserHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 计价业务服务：管理端维护 5 组计价规则与两个定制标量，H5 只读启用项。
 *
 * <p>权限：读接口登录即可；写接口仅 ADMIN（{@link #requireAdmin()} 统一闸门）。
 * 分组固定为 {@link #GROUPS}，不接受动态分组，与原型 pricingRules 的 PRICING_GROUPS 对齐。
 */
@Service
public class PricingService {

    private static final Logger log = LoggerFactory.getLogger(PricingService.class);

    private static final String ROLE_ADMIN = "ADMIN";

    /** 预设图案组：0 元可选项，写入时值统一归 0，不参与计价 */
    private static final String GROUP_PATTERN = "pattern";

    /** 合法计价分组白名单（refund 即原字典 refund_rule） */
    private static final Set<String> GROUPS = Set.of("tier", "duration", "addon", "pattern", "refund");

    /** 五个分组的固定返回顺序（管理端视图、H5 组状态接口共用，保证 Tab/列表顺序稳定） */
    private static final List<String> GROUP_ORDER = List.of("tier", "duration", "addon", "pattern", "refund");

    /**
     * 分组 → 分组总闸配置键（sys_config 布尔）。组开关与行级 status 是两层：
     * 组开关管「H5 整组是否可选」，行 status 管组内单项；关组不改任何行 status。
     */
    private static final Map<String, String> GROUP_ENABLED_KEYS;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("tier", ConfigKeys.PRICING_TIER_ENABLED);
        m.put("duration", ConfigKeys.PRICING_DURATION_ENABLED);
        m.put("addon", ConfigKeys.PRICING_ADDON_ENABLED);
        m.put("pattern", ConfigKeys.PRICING_PATTERN_ENABLED);
        m.put("refund", ConfigKeys.PRICING_REFUND_ENABLED);
        GROUP_ENABLED_KEYS = Map.copyOf(m);
    }

    /** 定制价 / 支付时限缺省值（sys_config 尚未写入时兜底，对齐原型种子） */
    private static final BigDecimal DEFAULT_TEXT_PRICE = new BigDecimal("2000");
    private static final BigDecimal DEFAULT_LOGO_PRICE = new BigDecimal("5000");
    private static final int DEFAULT_PAY_EXPIRE = 15;
    /** 定制价上限（元） */
    private static final BigDecimal CUSTOM_FEE_MAX = new BigDecimal("100000");

    private final PricingRuleRepository ruleRepository;
    private final SysConfigRepository configRepository;

    public PricingService(PricingRuleRepository ruleRepository, SysConfigRepository configRepository) {
        this.ruleRepository = ruleRepository;
        this.configRepository = configRepository;
    }

    /* ═══════════════════ 管理端：分组视图 ═══════════════════ */

    /** 全部分组的管理端视图（含停用项），按固定分组顺序返回；每组带分组总闸 enabled */
    public List<PricingGroupVO> listAllGroups() {
        List<PricingGroupVO> result = new ArrayList<>();
        for (String group : GROUP_ORDER) {
            result.add(toGroupVO(group));
        }
        return result;
    }

    /** 单个分组的管理端视图（含停用项与分组总闸状态） */
    public PricingGroupVO getGroup(String group) {
        requireGroup(group);
        return toGroupVO(group);
    }

    /** 组装单个分组管理端视图：items 始终全量（含停用行），enabled 反映分组总闸 */
    private PricingGroupVO toGroupVO(String group) {
        return new PricingGroupVO(group, isGroupEnabled(group), toVOList(ruleRepository.findByGroup(group)));
    }

    /* ═══════════════════ 管理端 / H5：分组总闸 ═══════════════════ */

    /** H5 组状态视图：按固定顺序返回五组总闸，供 H5 决定哪些组需要进一步请求 */
    public List<GroupStatusVO> listGroupStatus() {
        List<GroupStatusVO> result = new ArrayList<>();
        for (String group : GROUP_ORDER) {
            result.add(new GroupStatusVO(group, isGroupEnabled(group)));
        }
        return result;
    }

    /** 改分组总闸（仅 ADMIN）；只写 sys_config 布尔键，不触碰 pricing_rule 各行 status */
    public void updateGroupSwitch(String group, GroupSwitchUpdateRequest request) {
        requireAdmin();
        requireGroup(group);
        if (request == null || request.enabled() == null) {
            throw new BizException(400, "enabled 不能为空（true/false）");
        }
        // sys_config 布尔统一存 JSON true/false（String.valueOf 落库即 JSON 布尔）
        configRepository.upsertValue(GROUP_ENABLED_KEYS.get(group), String.valueOf(request.enabled()));
    }

    /**
     * 整组保存：先完整校验入参，再在同一事务内清空该组、按列表顺序重插，sort 即列表序号。
     * 规则表无任何外键引用其主键（订单存价格快照），故重建换 id 无业务损害，
     * 同时天然保证组内排序与 item_key 唯一。
     */
    @Transactional
    public void replaceGroup(String group, PricingGroupSaveRequest request) {
        requireAdmin();
        requireGroup(group);
        if (request == null || request.items() == null) {
            throw new BizException(400, "请求体不能为空");
        }

        // 1) 先在内存里把整组规则构建并校验完，任何一行不合法都直接抛错，不碰数据库
        List<PricingRule> toSave = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        int sort = 1;
        for (PricingGroupSaveRequest.Item item : request.items()) {
            String key = InputLimits.require(item.itemKey(), InputLimits.PRICING_ITEM_KEY, "计价键");
            String label = InputLimits.require(item.itemLabel(), InputLimits.PRICING_ITEM_LABEL, "计价文案");
            if (!seenKeys.add(key)) {
                throw new BizException(400, "组内键「" + key + "」重复");
            }
            // 按分组校验业务语义（架次数/分钟数必须正整数、退款比例 0-1 等）。
            // 只靠管理端控件限制挡不住脚本直调：一个非法 key 就能让 H5 公开计价接口整页 500。
            PricingRule rule = new PricingRule();
            rule.setGroupCode(group);
            rule.setItemKey(key);
            rule.setItemLabel(label);
            rule.setItemValue(normalizedValueOf(group, key, item.itemValue()));
            rule.setExtra(InputLimits.optional(item.extra(), InputLimits.EXTRA, "附加说明"));
            rule.setSort(sort++);
            rule.setStatus(normalizeStatus(item.status()));
            toSave.add(rule);
        }

        // 2) 校验全通过，事务内清空旧组并重插（同事务保证要么全成功、要么一起回滚）
        ruleRepository.deleteByGroup(group);
        for (PricingRule rule : toSave) {
            ruleRepository.insert(rule);
        }
    }

    /* ═══════════════════ 管理端：单项编辑 / 启停 ═══════════════════ */

    /** 单项更新（开关仅传 status 也走这里）；字段为 null 保留原值，仅 ADMIN */
    public void updateRule(Long id, PricingRuleUpdateRequest request) {
        requireAdmin();
        PricingRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new BizException(404, "计价规则不存在"));
        if (request == null) {
            throw new BizException(400, "请求体不能为空");
        }

        if (request.itemKey() != null) {
            String key = InputLimits.require(request.itemKey(), InputLimits.PRICING_ITEM_KEY, "计价键");
            if (!key.equals(rule.getItemKey())
                    && ruleRepository.existsKey(rule.getGroupCode(), key, id)) {
                throw new BizException(400, "键「" + key + "」在该分组已存在");
            }
            rule.setItemKey(key);
        }
        if (request.itemLabel() != null) {
            rule.setItemLabel(InputLimits.require(
                    request.itemLabel(), InputLimits.PRICING_ITEM_LABEL, "计价文案"));
        }
        if (request.itemValue() != null) {
            rule.setItemValue(normalizeValue(request.itemValue()));
        }
        if (request.extra() != null) {
            rule.setExtra(InputLimits.optional(request.extra(), InputLimits.EXTRA, "附加说明"));
        }
        if (request.sort() != null) {
            if (request.sort() < 0) {
                throw new BizException(400, "排序号需为不小于 0 的整数");
            }
            rule.setSort(request.sort());
        }
        if (request.status() != null) {
            rule.setStatus(normalizeStatus(request.status()));
        }
        // 一次请求可能只改一个字段，但校验必须按「改完后的最终状态」做：
        // 先改 value 再改 key 的两次请求各自合法、合起来可能仍是脏数据。
        rule.setItemValue(normalizedValueOf(rule.getGroupCode(), rule.getItemKey(), rule.getItemValue()));
        ruleRepository.update(rule);
    }

    /* ═══════════════════ 管理端：定制收费标量 ═══════════════════ */

    /** 读两个定制价（缺失给默认值） */
    public CustomFeeVO getCustomFees() {
        return new CustomFeeVO(
                readDecimal(ConfigKeys.PRICING_CUSTOM_TEXT, DEFAULT_TEXT_PRICE),
                readDecimal(ConfigKeys.PRICING_CUSTOM_LOGO, DEFAULT_LOGO_PRICE));
    }

    /** 保存定制价：传哪个改哪个，范围 0-100000，仅 ADMIN */
    public void saveCustomFees(CustomFeeRequest request) {
        requireAdmin();
        if (request == null) {
            throw new BizException(400, "请求体不能为空");
        }
        if (request.customTextPrice() != null) {
            configRepository.upsertValue(ConfigKeys.PRICING_CUSTOM_TEXT,
                    checkCustomFee(request.customTextPrice(), "定制文字价格").toPlainString());
        }
        if (request.customLogoPrice() != null) {
            configRepository.upsertValue(ConfigKeys.PRICING_CUSTOM_LOGO,
                    checkCustomFee(request.customLogoPrice(), "LOGO 定制价格").toPlainString());
        }
    }

    /* ═══════════════════ H5：只读启用视图 ═══════════════════ */

    /**
     * H5 下单计价视图：只含「分组总闸开启 且 行 status=1」的项，字段对齐原型 priceRules，
     * 一次拿全下单所需规则。组总闸关闭时该组直接返回空数组（不查行、不返回任何项）；
     * 定制价与支付时限不属于任何分组，不受组开关影响。
     * 时段不在此返回（P4 决策砍掉 timeSlots，时段由档期 openSlots 驱动）。
     */
    public PricingPublicVO getPublicPricing() {
        CustomFeeVO fees = getCustomFees();
        List<PricingRule> tiers = enabledRulesIfGroupOn("tier");
        List<PricingRule> durations = enabledRulesIfGroupOn("duration");
        List<PricingRule> addons = enabledRulesIfGroupOn("addon");
        List<PricingRule> patterns = enabledRulesIfGroupOn("pattern");

        return new PricingPublicVO(
                toPublicTiers(tiers),
                toPublicDurations(durations),
                fees.customTextPrice(),
                fees.customLogoPrice(),
                toPublicAddons(addons),
                toPublicPatterns(patterns),
                readInt(ConfigKeys.PAY_EXPIRE_MINUTES, DEFAULT_PAY_EXPIRE));
    }

    /** 退款阶梯只读视图：refund 组总闸开启时才取启用项，按 minHours 降序；关组返回空数组 */
    public List<RefundRuleVO> getRefundRules() {
        List<RefundRuleVO> list = new ArrayList<>();
        for (PricingRule rule : enabledRulesIfGroupOn("refund")) {
            Integer minHours = tryParseIntKey(rule.getItemKey());
            if (minHours == null || minHours < 0 || !isRatio(rule.getItemValue())) {
                log.warn("H5 退款阶梯跳过脏行：id={}, key={}, value={}，请在管理端计价页修正",
                        rule.getId(), rule.getItemKey(), rule.getItemValue());
                continue;
            }
            list.add(new RefundRuleVO(minHours, rule.getItemValue(), rule.getItemLabel()));
        }
        list.sort((a, b) -> Integer.compare(b.minHours(), a.minHours()));
        return list;
    }

    /**
     * 组总闸开启 → 返回该组启用行；关闭 → 返回空列表（短路，不查库）。
     * 组开关与行 status 是两层 AND 过滤，本方法把两层收口在一处，H5 装配统一调用。
     */
    private List<PricingRule> enabledRulesIfGroupOn(String group) {
        if (!isGroupEnabled(group)) {
            return List.of();
        }
        return ruleRepository.findEnabledByGroup(group);
    }

    /* ═══════════════════ 私有校验 / 转换 ═══════════════════ */

    /** 写操作角色闸门：非 ADMIN 一律 403 */
    private void requireAdmin() {
        LoginUser user = LoginUserHolder.get();
        if (user == null) {
            throw new BizException(401, "未登录或登录已失效，请重新登录");
        }
        if (!ROLE_ADMIN.equals(user.getRole())) {
            throw new BizException(403, "无权限：仅管理员可修改计价规则");
        }
    }

    /** 分组必须在白名单内，否则 400 */
    private void requireGroup(String group) {
        if (group == null || !GROUPS.contains(group)) {
            throw new BizException(400, "非法的计价分组：" + group);
        }
    }

    private BigDecimal checkCustomFee(BigDecimal value, String field) {
        if (value.signum() < 0 || value.compareTo(CUSTOM_FEE_MAX) > 0) {
            throw new BizException(400, field + "需在 0-100000 之间");
        }
        return value;
    }

    /** 数值缺省归 0，绝不落 null（表列 NOT NULL） */
    private BigDecimal normalizeValue(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 状态只接受 0/1，缺省按启用 1 */
    private Integer normalizeStatus(Integer status) {
        return status != null && status == 0 ? 0 : 1;
    }

    /** 从 sys_config 读 decimal 配置；缺失或被改脏时回退默认值并告警（读接口不因一条脏配置 500） */
    private BigDecimal readDecimal(String key, BigDecimal fallback) {
        Optional<String> raw = configRepository.findValue(key)
                .map(String::trim)
                .filter(s -> !s.isEmpty());
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.get());
        } catch (NumberFormatException e) {
            log.warn("sys_config.{} 的值「{}」不是合法数字，回退默认 {}；请在管理端重新保存计价配置",
                    key, raw.get(), fallback.toPlainString());
            return fallback;
        }
    }

    /** 从 sys_config 读 int 配置；缺失或被改脏时回退默认值并告警 */
    private int readInt(String key, int fallback) {
        Optional<String> raw = configRepository.findValue(key)
                .map(String::trim)
                .filter(s -> !s.isEmpty());
        if (raw.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.get());
        } catch (NumberFormatException e) {
            log.warn("sys_config.{} 的值「{}」不是整数，回退默认 {}；请在管理端重新保存计价配置",
                    key, raw.get(), fallback);
            return fallback;
        }
    }

    /**
     * 读某分组总闸。sys_config 布尔统一存 JSON true/false，取出即字符串 "true"/"false"，
     * 用 {@link Boolean#parseBoolean} 解析（仅 "true" 忽略大小写为真）。
     * fail-open：键缺失 / 空白 / 非法值一律视为启用，避免漏配导致整组计价在 H5 消失。
     */
    private boolean isGroupEnabled(String group) {
        String key = GROUP_ENABLED_KEYS.get(group);
        return configRepository.findValue(key)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Boolean::parseBoolean)
                .orElse(true);
    }

    /**
     * 写入前按分组校验业务语义，并对 pattern 组把值统一归 0；不合法直接 400。
     *
     * <p>规则口径：tier 的 key = 架次数（正整数）、value = 价格（≥0）；duration 的 key = 分钟数
     * （正整数）、value = 加价（≥0）；refund 的 key = 退款小时下限（≥0 整数）、value = 比例（0-1）；
     * addon 的 value ≥0（key 是英文标识，不做数字约束）；pattern 是 0 元可选项。
     */
    private BigDecimal normalizedValueOf(String group, String key, BigDecimal rawValue) {
        BigDecimal value = normalizeValue(rawValue);
        switch (group) {
            case "tier" -> {
                Integer drones = tryParseIntKey(key);
                requireIntKey(drones != null && drones > 0, key, "架次数需为正整数");
                requireNonNegative(value, "架次价格");
            }
            case "duration" -> {
                Integer minutes = tryParseIntKey(key);
                requireIntKey(minutes != null && minutes > 0, key, "表演时长（分钟）需为正整数");
                requireNonNegative(value, "时长加价");
            }
            case "refund" -> {
                Integer hours = tryParseIntKey(key);
                requireIntKey(hours != null && hours >= 0, key, "退款小时下限需为不小于 0 的整数");
                if (!isRatio(value)) {
                    throw new BizException(400, "退款比例需在 0-1 之间（当前「" + value.toPlainString() + "」）");
                }
            }
            case "addon" -> requireNonNegative(value, "附加服务价格");
            case GROUP_PATTERN -> value = BigDecimal.ZERO;
            default -> throw new BizException(400, "非法的计价分组：" + group);
        }
        return value;
    }

    private void requireIntKey(boolean valid, String key, String message) {
        if (!valid) {
            throw new BizException(400, message + "（当前「" + trim(key) + "」）");
        }
    }

    private void requireNonNegative(BigDecimal value, String field) {
        if (value.signum() < 0) {
            throw new BizException(400, field + "不能为负数（当前「" + value.toPlainString() + "」）");
        }
    }

    /** 退款比例必须在 [0,1]：>1 等于允许退 200%，属于资金口径错误 */
    private boolean isRatio(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.compareTo(BigDecimal.ONE) <= 0;
    }

    /** 宽松解析组内整数键：脏数据返回 null，由调用方决定跳过并告警（公开视图不能让整页 500） */
    private Integer tryParseIntKey(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(key.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /* ── H5 公开视图装配：脏行跳过 + WARN，不用 500 打死整个用户端计价页 ── */

    private List<PricingPublicVO.Tier> toPublicTiers(List<PricingRule> rules) {
        List<PricingPublicVO.Tier> list = new ArrayList<>();
        for (PricingRule rule : rules) {
            Integer drones = tryParseIntKey(rule.getItemKey());
            if (drones == null || drones <= 0 || rule.getItemValue() == null || rule.getItemValue().signum() < 0) {
                log.warn("H5 计价视图跳过脏行（tier）：id={}, key={}, value={}，请在管理端计价页修正",
                        rule.getId(), rule.getItemKey(), rule.getItemValue());
                continue;
            }
            list.add(new PricingPublicVO.Tier(drones, rule.getItemValue(), trimToEmpty(rule.getExtra())));
        }
        return list;
    }

    private List<PricingPublicVO.Duration> toPublicDurations(List<PricingRule> rules) {
        List<PricingPublicVO.Duration> list = new ArrayList<>();
        for (PricingRule rule : rules) {
            Integer minutes = tryParseIntKey(rule.getItemKey());
            if (minutes == null || minutes <= 0
                    || rule.getItemValue() == null || rule.getItemValue().signum() < 0) {
                log.warn("H5 计价视图跳过脏行（duration）：id={}, key={}, value={}，请在管理端计价页修正",
                        rule.getId(), rule.getItemKey(), rule.getItemValue());
                continue;
            }
            list.add(new PricingPublicVO.Duration(minutes, rule.getItemValue(), rule.getItemLabel()));
        }
        return list;
    }

    private List<PricingPublicVO.Addon> toPublicAddons(List<PricingRule> rules) {
        List<PricingPublicVO.Addon> list = new ArrayList<>();
        for (PricingRule rule : rules) {
            if (rule.getItemValue() == null || rule.getItemValue().signum() < 0) {
                log.warn("H5 计价视图跳过脏行（addon）：id={}, key={}, value={}，请在管理端计价页修正",
                        rule.getId(), rule.getItemKey(), rule.getItemValue());
                continue;
            }
            list.add(new PricingPublicVO.Addon(rule.getItemKey(), rule.getItemLabel(), rule.getItemValue()));
        }
        return list;
    }

    private List<PricingPublicVO.Pattern> toPublicPatterns(List<PricingRule> rules) {
        return rules.stream()
                .map(rule -> new PricingPublicVO.Pattern(rule.getItemKey(), rule.getItemLabel()))
                .toList();
    }

    private List<PricingRuleVO> toVOList(List<PricingRule> rules) {
        return rules.stream().map(r -> new PricingRuleVO(
                r.getId(), r.getGroupCode(), r.getItemKey(), r.getItemLabel(),
                r.getItemValue(), trimToEmpty(r.getExtra()), r.getSort(), r.getStatus())).toList();
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
