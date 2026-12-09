package com.skyshow.dispatch.service;

import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.exc.StreamWriteException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.ConfigKeys;
import com.skyshow.dispatch.common.InputLimits;
import com.skyshow.dispatch.common.SlotRules;
import com.skyshow.dispatch.dto.schedule.DayClosedRequest;
import com.skyshow.dispatch.dto.schedule.DayNoteRequest;
import com.skyshow.dispatch.dto.schedule.DaySlotsRequest;
import com.skyshow.dispatch.dto.schedule.GlobalScheduleUpdateRequest;
import com.skyshow.dispatch.dto.schedule.GlobalScheduleVO;
import com.skyshow.dispatch.dto.schedule.PublicScheduleDayVO;
import com.skyshow.dispatch.dto.schedule.PublicScheduleMonthVO;
import com.skyshow.dispatch.dto.schedule.ScheduleCellVO;
import com.skyshow.dispatch.dto.schedule.ScheduleMonthVO;
import com.skyshow.dispatch.dto.schedule.SaveSlotsResult;
import com.skyshow.dispatch.entity.ScheduleDay;
import com.skyshow.dispatch.repository.ScheduleDayRepository;
import com.skyshow.dispatch.repository.SysConfigRepository;
import com.skyshow.dispatch.security.LoginUser;
import com.skyshow.dispatch.security.LoginUserHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.TreeSet;

/**
 * 档期业务服务：全局默认时段 / 预约窗口、按月日历、单日覆盖、openSlots 服务端派生。
 *
 * <p>两层模型：全局默认存 sys_config（schedule.*），单日覆盖存 schedule_days；
 * 某日无覆盖行则回退全局默认。容量 = 时段数，已订满时段在 openSlots 中过滤。
 * 权限：读登录即可，写仅 ADMIN。
 */
@Service
public class ScheduleService {

    private static final Logger log = LoggerFactory.getLogger(ScheduleService.class);

    private static final String ROLE_ADMIN = "ADMIN";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    /** 预约窗口约束与缺省值 */
    private static final int MIN_WINDOW = 7;
    private static final int MAX_WINDOW = 365;
    private static final int DEFAULT_WINDOW = 60;
    /** 单次查询区间跨度上限：月视图 31 天够用，季/年视图由调用方分片，同时挡住超量查询 */
    private static final int MAX_RANGE_DAYS = 62;
    /** 全局默认时段缺省值（sys_config 未配置时兜底） */
    private static final List<String> DEFAULT_SLOTS = List.of("19:00-20:00", "20:00-21:00", "21:00-22:00");

    private final ScheduleDayRepository dayRepository;
    private final SysConfigRepository configRepository;
    private final ObjectMapper objectMapper;

    public ScheduleService(ScheduleDayRepository dayRepository,
                           SysConfigRepository configRepository,
                           ObjectMapper objectMapper) {
        this.dayRepository = dayRepository;
        this.configRepository = configRepository;
        this.objectMapper = objectMapper;
    }

    /* ═══════════════════ 全局默认设置 ═══════════════════ */

    /** 读全局档期设置（默认时段 + 预约窗口，缺失给兜底） */
    public GlobalScheduleVO getGlobal() {
        return new GlobalScheduleVO(readDefaultSlots(), readBookingWindow());
    }

    /** 保存全局设置，传哪个改哪个；仅 ADMIN */
    public void updateGlobal(GlobalScheduleUpdateRequest request) {
        requireAdmin();
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        if (request.defaultSlots() != null) {
            // 复用统一时段规则：整点、去重、排序、非空、≤12、不可重叠
            List<String> slots = SlotRules.normalizeList(request.defaultSlots());
            configRepository.upsertValue(ConfigKeys.SCHEDULE_DEFAULT_SLOTS, toJson(slots));
        }
        if (request.bookingWindowDays() != null) {
            int window = request.bookingWindowDays();
            if (window < MIN_WINDOW || window > MAX_WINDOW) {
                throw new BusinessException(400, "预约窗口需在 7-365 天之间");
            }
            configRepository.upsertValue(ConfigKeys.SCHEDULE_BOOKING_WINDOW, String.valueOf(window));
        }
    }

    /* ═══════════════════ 月历 / 单日视图 ═══════════════════ */

    /** 装配 [from, to] 每天的档期单元格（含 openSlots 派生），区间跨度受限 */
    public ScheduleMonthVO getMonth(LocalDate from, LocalDate to) {
        validateRange(from, to);
        List<String> defaultSlots = readDefaultSlots();
        Map<LocalDate, ScheduleDay> overrides = new LinkedHashMap<>();
        for (ScheduleDay day : dayRepository.findBetween(from, to)) {
            overrides.put(day.getScheduleDate(), day);
        }
        // 一次聚合拿到区间内全部已订数，避免逐日逐时段 N+1 查询（31 天 × 3 段 = 93 条 SQL）
        Map<LocalDate, Map<String, Integer>> bookedByDate = new HashMap<>();
        for (ScheduleDayRepository.BookedSlotCount c : dayRepository.listBookedCounts(from, to)) {
            bookedByDate.computeIfAbsent(c.date(), k -> new LinkedHashMap<>()).put(c.slot(), c.count());
        }

        List<ScheduleCellVO> cells = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            cells.add(buildCell(d, overrides.get(d), defaultSlots,
                    bookedByDate.getOrDefault(d, Map.of())));
        }
        return new ScheduleMonthVO(cells, defaultSlots, readBookingWindow());
    }

    /**
     * H5 匿名只读区间：只允许今天起、预约窗口内的档期。
     * 防止匿名调用方拉超长区间（@public 无鉴权，不限区间等于公开的数据库放大器）。
     *
     * <p>返回独立的公开 VO：内部备注（note）、分时段已订明细（bookedSlots）、配置态
     * （slotsOverridden）一律不外露（测试报告 BE-11），只给「能不能约」所需字段。
     */
    public PublicScheduleMonthVO getPublicMonth(LocalDate from, LocalDate to) {
        validateRange(from, to);
        LocalDate today = LocalDate.now();
        int window = readBookingWindow();
        if (from.isBefore(today)) {
            throw new BusinessException(400, "只能查询今天及以后的档期");
        }
        if (to.isAfter(today.plusDays(window))) {
            throw new BusinessException(400, "只能查询未来 " + window + " 天内的档期");
        }
        ScheduleMonthVO adminView = getMonth(from, to);
        List<PublicScheduleDayVO> days = adminView.days().stream()
                .map(this::toPublicDay)
                .toList();
        return new PublicScheduleMonthVO(days, adminView.defaultSlots(), adminView.bookingWindowDays());
    }

    /** 管理端单日视图 → H5 公开单日视图：只保留日期、是否休整、时段、可约时段、名额、当日已订总数 */
    private PublicScheduleDayVO toPublicDay(ScheduleCellVO cell) {
        Map<String, Integer> bookedSlots = cell.bookedSlots();
        int booked = bookedSlots == null ? 0
                : bookedSlots.values().stream().mapToInt(Integer::intValue).sum();
        return new PublicScheduleDayVO(
                cell.date(), cell.closed(), cell.slots(), cell.openSlots(), cell.limit(), booked);
    }

    /** 单日视图（H5 下单选时段用），含 openSlots */
    public ScheduleCellVO getDay(LocalDate date) {
        List<String> defaultSlots = readDefaultSlots();
        ScheduleDay override = dayRepository.findByDate(date).orElse(null);
        return buildCell(date, override, defaultSlots, bookedCounts(date));
    }

    /* ═══════════════════ 单日写操作（仅 ADMIN）═══════════════════ */

    /**
     * 配置单日时段；slots=null 恢复默认，空列表=当日不接单。
     *
     * <p>已订时段不可被单方面撤销：即便不在请求列表里也强制保留，并在返回体 blocked 中回报；
     * 保留后与请求时段重叠则整批 400（不写半截），避免订单挂在已消失的时段上。
     *
     * <p>并发口径：整段在一个事务内，先占位再对该日行加排他锁（{@code SELECT ... FOR UPDATE}），
     * 把「读现状 → 校验 → 写」收成原子操作。两个管理员同时改同一天时后者会被行锁阻塞，
     * 等前者提交后才读到新值，不会再把对方刚写的内容静默覆盖掉。
     */
    @Transactional
    public SaveSlotsResult saveDaySlots(LocalDate date, DaySlotsRequest request) {
        requireAdmin();
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        dayRepository.ensureRow(date);
        ScheduleDay existing = lockDay(date);
        Map<String, Integer> booked = bookedCounts(date);
        // 说明长度对齐 schedule_days.note VARCHAR(100)：超长此前会撞 MySQL 变 500
        String note = request.note() != null
                ? InputLimits.optional(request.note(), InputLimits.SCHEDULE_NOTE, "单日说明")
                : trimToEmpty(existing.getNote(), "");

        if (request.slots() == null) {
            return restoreDefaultSlots(date, existing, booked, note);
        }
        // 休整日不允许直接配时段：必须先「恢复营业」。此前是静默把 closed 改回 0，
        // 调用方（脚本 / 第三方 / 未来 H5 管理端）无法感知状态被改，与前端「先恢复营业」话术矛盾。
        if (isClosed(existing)) {
            throw new BusinessException(400, "该日为休整日，请先恢复营业再配置接单时段");
        }
        // 显式时段：空数组合法（不接单）；非空则走统一规则校验
        List<String> wanted = request.slots().isEmpty()
                ? List.of()
                : SlotRules.normalizeList(request.slots());
        List<String> merged = mergeKeepingBooked(wanted, booked);
        dayRepository.upsertDay(date, 0, toJson(merged), note);
        return new SaveSlotsResult(date.format(DATE_FMT), merged, blockedOf(booked, wanted));
    }

    /**
     * slots=null：回退全局默认时段。
     *
     * <p>若该日已订时段不在全局默认里，回退会让已售名额凭空消失，因此这些时段必须保留并写回覆盖行；
     * 都能被默认覆盖时保持原语义（删除覆盖行），但行上还有备注 / 休整标记时只清 slots、不删行，
     * 避免「恢复默认时段」顺手把特殊日标注一起清掉。
     */
    private SaveSlotsResult restoreDefaultSlots(LocalDate date, ScheduleDay existing,
                                                Map<String, Integer> booked, String note) {
        List<String> defaults = readDefaultSlots();
        List<String> missing = booked.keySet().stream()
                .filter(slot -> !defaults.contains(slot))
                .sorted()
                .toList();
        if (!missing.isEmpty()) {
            if (isClosed(existing)) {
                throw new BusinessException(400, "该日已设为休整日但仍有订单占用时段，请先处理订单再修改档期");
            }
            List<String> merged = mergeKeepingBooked(defaults, booked);
            dayRepository.upsertDay(date, 0, toJson(merged), note);
            return new SaveSlotsResult(date.format(DATE_FMT), merged, blockedOf(booked, defaults));
        }
        boolean closed = isClosed(existing);
        if (existing.getId() == null) {
            // 从未配置过的日期：只有带说明时才需要建行，否则保持「沿用默认」不建行
            if (!note.isEmpty()) {
                dayRepository.upsertDay(date, 0, null, note);
            }
            return new SaveSlotsResult(date.format(DATE_FMT), defaults, List.of());
        }
        if (closed || !note.isEmpty()) {
            dayRepository.upsertDay(date, closed ? 1 : 0, null, note);
        } else {
            dayRepository.deleteByDate(date);
        }
        return new SaveSlotsResult(date.format(DATE_FMT), closed ? List.of() : defaults, List.of());
    }

    /**
     * 设置 / 取消休整日。
     *
     * <p>已有订单的日子不允许停工：休整日 slots 为空、limit=0，H5 查不到任何可约时段，
     * 已付款订单会变成「休整日里的订单」，执行端与客户感知都会炸。存量订单需先走改期 / 退款。
     *
     * <p>并发口径：先占位再对该日行加排他锁，把「数订单 → 判定 → 写休整」收进同一事务。
     * 这样「数到 0 单」与「写 closed=1」之间不再有窗口，判定结果就是写入时的真实状态。
     */
    @Transactional
    public void setClosed(LocalDate date, DayClosedRequest request) {
        requireAdmin();
        if (request == null || request.closed() == null) {
            throw new BusinessException(400, "休整标记不能为空");
        }
        dayRepository.ensureRow(date);
        ScheduleDay existing = lockDay(date);
        int closed = request.closed() ? 1 : 0;
        if (closed == 1) {
            int booked = dayRepository.countBookedDay(date);
            if (booked > 0) {
                throw new BusinessException(400, "该日已有 " + booked + " 单订单，不能设为休整日");
            }
        }
        String note = request.note() != null
                ? InputLimits.optional(request.note(), InputLimits.SCHEDULE_NOTE, "单日说明")
                : trimToEmpty(existing.getNote(), "");
        dayRepository.upsertDay(date, closed, existing.getSlots(), note);
    }

    /**
     * 只写单日说明（节假日 / 特殊日标注），不动接单时段与休整状态；空串 = 取消标注。
     *
     * <p>此前 note 只能借 closed 端点写入，且必须回传 closed 原值，并发下会把别人刚设的
     * 休整状态翻回去。独立端点让「改说明」与「改档期状态」互不干扰，返回最新单日视图供前端回填。
     *
     * <p>并发口径：同样在事务内对该日行加排他锁再读写，避免两个端点同时改同一天时互相覆盖。
     *
     * <p>「清空说明」不写空行：该日本无覆盖行时直接返回当前视图（沿用全局默认）。
     * 若照旧先 ensureRow 再判断「有无行」，判断永远为「有」——占位行就是为加锁而建的，
     * 于是 PUT {} / {"note":""} 会给一个从没配置过的日期落下 closed=0 / slots=NULL / note='' 的行。
     * 读路径虽然等价，但库里凭空多出无意义行，也让「有无覆盖行」这个判定失真。
     */
    @Transactional
    public ScheduleCellVO saveDayNote(LocalDate date, DayNoteRequest request) {
        requireAdmin();
        if (request == null) {
            throw new BusinessException(400, "请求体不能为空");
        }
        String note = InputLimits.optional(request.note(), InputLimits.SCHEDULE_NOTE, "单日说明");
        // 无覆盖行 + 空说明 = 无事可做：提前返回，避免为了加锁而把空行留在库里
        if (note.isEmpty() && dayRepository.findByDate(date).isEmpty()) {
            return getDay(date);
        }
        // 走到这里必然要写：非空说明（可能首次建行）或已有行要清空说明。ensureRow 保证有行可锁。
        dayRepository.ensureRow(date);
        ScheduleDay existing = lockDay(date);
        dayRepository.upsertDay(date, isClosed(existing) ? 1 : 0, existing.getSlots(), note);
        return getDay(date);
    }

    /* ═══════════════════ 内部装配 ═══════════════════ */

    /**
     * 取该日配置并加排他锁（必须在事务内）。调用前须先 {@link ScheduleDayRepository#ensureRow}，
     * 否则「无行可锁」会让并发写全部落空。
     *
     * <p>理论上 ensureRow 之后必然有行，这里仍保留兜底：行若因极端情况缺失，按「沿用默认」处理，
     * 而不是抛 NPE 变成 500。
     */
    private ScheduleDay lockDay(LocalDate date) {
        ScheduleDay locked = dayRepository.lockByDate(date);
        return locked != null ? locked : newDay(date);
    }

    /** 该日是否休整日（无覆盖行视为正常营业） */
    private boolean isClosed(ScheduleDay day) {
        return day.getClosed() != null && day.getClosed() == 1;
    }

    /** 该日各时段的有效订单数（slot → 订单数），口径同 countBookedSlot */
    private Map<String, Integer> bookedCounts(LocalDate date) {
        // 同一时段理论上只有一行；万一重复，按「后到覆盖」保留，与原 put 循环语义一致
        return dayRepository.listBookedCounts(date, date).stream()
                .collect(Collectors.toMap(
                        ScheduleDayRepository.BookedSlotCount::slot,
                        ScheduleDayRepository.BookedSlotCount::count,
                        (previous, current) -> current,
                        LinkedHashMap::new));
    }

    /**
     * 把已订时段强制并入请求时段：客户已买断的名额不能被管理员单方面删掉。
     * 并入后仍须满足时段规则：超出单日上限或与请求时段重叠都直接 400（重叠无法「既保留又满足」）。
     */
    private List<String> mergeKeepingBooked(List<String> base, Map<String, Integer> booked) {
        Set<String> union = new TreeSet<>(base);
        union.addAll(booked.keySet());
        List<String> merged = new ArrayList<>(union);
        if (merged.size() > SlotRules.MAX_SLOTS_PER_DAY) {
            throw new BusinessException(400, "该日保留已订时段后超过 " + SlotRules.MAX_SLOTS_PER_DAY
                    + " 段，请先走改期 / 退款处理订单");
        }
        List<String> overlap = SlotRules.findOverlap(merged);
        if (overlap != null) {
            String bookedSlot = booked.containsKey(overlap.get(0)) ? overlap.get(0) : overlap.get(1);
            String other = bookedSlot.equals(overlap.get(0)) ? overlap.get(1) : overlap.get(0);
            throw new BusinessException(400, "时段「" + other + "」与已有订单的时段「" + bookedSlot
                    + "」重叠：已订时段不可撤销，请避开后再配置，或先走改期 / 退款流程");
        }
        return merged;
    }

    /** 因已订被强制保留（不在请求列表里）的时段明细，供前端提示 */
    private List<SaveSlotsResult.BlockedSlot> blockedOf(Map<String, Integer> booked,
                                                        List<String> requested) {
        List<SaveSlotsResult.BlockedSlot> list = new ArrayList<>();
        booked.entrySet().stream()
                .filter(e -> !requested.contains(e.getKey()))
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> list.add(new SaveSlotsResult.BlockedSlot(e.getKey(), e.getValue())));
        return list;
    }

    /** 区间合法性：顺序正确且跨度不超过上限（超长区间 = 超量查询，直接 400 挡在入口） */
    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new BusinessException(400, "日期区间非法");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new BusinessException(400, "查询区间跨度过长，最多 " + MAX_RANGE_DAYS + " 天");
        }
    }

    /** 组装单日单元格：决定 slots、closed，再服务端派生 bookedSlots / openSlots / limit */
    private ScheduleCellVO buildCell(LocalDate date, ScheduleDay override, List<String> defaultSlots,
                                     Map<String, Integer> bookedCounts) {
        boolean closed = override != null && override.getClosed() != null && override.getClosed() == 1;
        boolean slotsOverridden = override != null && override.getSlots() != null;

        List<String> slots;
        if (closed) {
            // 休整日：不开放任何时段
            slots = List.of();
        } else if (override != null && override.getSlots() != null) {
            // 显式覆盖：null 才回退默认，空数组即不接单
            slots = parseSlots(override.getSlots());
        } else {
            slots = defaultSlots;
        }

        // 已订数由调用方一次聚合传入（不再逐时段查库），派生出可预约时段（订满 ≥1 即过滤，一个时段一个名额）
        Map<String, Integer> bookedSlots = new LinkedHashMap<>();
        List<String> openSlots = new ArrayList<>();
        for (String slot : slots) {
            int booked = bookedCounts.getOrDefault(slot, 0);
            bookedSlots.put(slot, booked);
            if (booked < 1) {
                openSlots.add(slot);
            }
        }

        String note = override != null ? trimToEmpty(override.getNote(), "") : "";
        return new ScheduleCellVO(
                date.format(DATE_FMT),
                slots,
                openSlots,
                bookedSlots,
                slots.size(),
                closed,
                slotsOverridden,
                note);
    }

    private ScheduleDay newDay(LocalDate date) {
        ScheduleDay day = new ScheduleDay();
        day.setScheduleDate(date);
        day.setClosed(0);
        return day;
    }

    /* ═══════════════════ sys_config 读写 ═══════════════════ */

    private List<String> readDefaultSlots() {
        return configRepository.findValue(ConfigKeys.SCHEDULE_DEFAULT_SLOTS)
                .map(this::parseSlots)
                .orElse(DEFAULT_SLOTS);
    }

    /** 读预约窗口：配置缺失或被改脏时回退默认值并告警，读接口不因一条脏配置 500 */
    private int readBookingWindow() {
        String raw = configRepository.findValue(ConfigKeys.SCHEDULE_BOOKING_WINDOW)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .orElse(null);
        if (raw == null) {
            return DEFAULT_WINDOW;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            log.warn("sys_config.{} 的值「{}」不是整数，回退默认 {} 天；请在管理端重新保存档期设置",
                    ConfigKeys.SCHEDULE_BOOKING_WINDOW, raw, DEFAULT_WINDOW);
            return DEFAULT_WINDOW;
        }
    }

    private List<String> parseSlots(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
            return list == null ? List.of() : list;
        } catch (StreamReadException e) {
            throw new BusinessException(500, "档期时段配置数据格式错误");
        }
    }

    private String toJson(List<String> slots) {
        try {
            return objectMapper.writeValueAsString(slots);
        } catch (StreamWriteException e) {
            throw new BusinessException(500, "档期时段序列化失败");
        }
    }

    /* ═══════════════════ 工具 ═══════════════════ */

    /** 解析 YYYY-MM-DD，非法统一 400 */
    public static LocalDate parseDate(String date) {
        try {
            return LocalDate.parse(date, DATE_FMT);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new BusinessException(400, "日期格式错误，应为 YYYY-MM-DD");
        }
    }

    private String trimToEmpty(String s, String fallback) {
        if (s != null) {
            return s.trim();
        }
        return fallback == null ? "" : fallback;
    }

    private void requireAdmin() {
        LoginUser user = LoginUserHolder.get();
        if (user == null) {
            throw new BusinessException(401, "未登录或登录已失效，请重新登录");
        }
        if (!ROLE_ADMIN.equals(user.getRole())) {
            throw new BusinessException(403, "无权限：仅管理员可修改档期配置");
        }
    }
}
