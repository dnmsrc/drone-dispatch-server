package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.H5UnauthorizedException;
import com.skyshow.dispatch.config.SmsProperties;
import com.skyshow.dispatch.dto.h5.H5BindPhoneRequest;
import com.skyshow.dispatch.dto.h5.H5BindResult;
import com.skyshow.dispatch.dto.h5.H5CodeRequest;
import com.skyshow.dispatch.dto.h5.H5LoginResponse;
import com.skyshow.dispatch.dto.h5.H5MeResponse;
import com.skyshow.dispatch.dto.h5.H5ProfileVO;
import com.skyshow.dispatch.dto.h5.H5SmsCodeRequest;
import com.skyshow.dispatch.dto.h5.H5SmsCodeResponse;
import com.skyshow.dispatch.dto.h5.H5SmsLoginRequest;
import com.skyshow.dispatch.dto.h5.H5UserVO;
import com.skyshow.dispatch.entity.User;
import com.skyshow.dispatch.repository.UserRepository;
import com.skyshow.dispatch.security.H5LoginUser;
import com.skyshow.dispatch.security.H5LoginUserHolder;
import com.skyshow.dispatch.security.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * H5 用户端鉴权与身份绑定服务。
 *
 * <p>两条登录通道最终落到同一张 {@code users} 表：微信 code 换 openid 是一条身份位，
 * 手机号 + 验证码是另一条身份位；同一个真人在两端各建过一个账号时，由用户在「我的」里
 * 主动绑定，触发账号合并（业务规则严格按 docs/账号合并契约.md 实现，这里不另立口径）。
 *
 * <p>错误码沿用 H5 前端既有约定，不自造码段：
 * 40001 参数 / 授权码缺失、40002 手机号格式、40003 验证码为空、40004 验证码错误或过期、
 * 40005 当前账号已绑定其他手机号、40006 当前账号已绑定其他微信、40100 未登录 / 登录失效。
 * 429 沿用管理端登录限流的「太频繁」口径。
 *
 * <p>合并的合法性来自<b>服务端验证过的身份</b>：短信验证码证明这个号归他，微信 code 由微信
 * 签名保证 openid 归他。客户端声称的 phone/openid 提示一律不采信（那等于任意绑定他人账号）。
 */
@Service
public class H5AuthService {

    private static final Logger log = LoggerFactory.getLogger(H5AuthService.class);

    /** 手机号格式（大陆 11 位）；与 H5 前端 PHONE_RE 一致。 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    /** 微信新账号的占位昵称前缀，形如「微信用户_a1b2」。 */
    private static final String WECHAT_NICKNAME_PREFIX = "微信用户_";

    /** 手机号新账号的占位昵称前缀，形如「用户6601」。 */
    private static final String PHONE_NICKNAME_PREFIX = "用户";

    /** 合并链最大回溯深度，防脏数据成环。正常只有一层。 */
    private static final int MAX_MERGE_DEPTH = 5;

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final WechatClient wechatClient;
    private final SmsCodeService smsCodeService;
    private final SmsProperties smsProperties;

    public H5AuthService(UserRepository userRepository, JwtUtil jwtUtil,
                         WechatClient wechatClient, SmsCodeService smsCodeService,
                         SmsProperties smsProperties) {
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.wechatClient = wechatClient;
        this.smsCodeService = smsCodeService;
        this.smsProperties = smsProperties;
    }

    /* ═══════════════════════ 登录 ═══════════════════════ */

    /**
     * 微信网页授权登录：code → openid → 有账号则登录，没有则建档。
     *
     * <p>登录通道本身不做合并：新 openid 若已挂在别的账号上，那它就是那个账号的身份位，
     * 直接登录那个账号即可（身份位唯一，不可能同时属于两个账号）。
     */
    public H5LoginResponse wechatLogin(H5CodeRequest request) {
        String code = requireWechatCode(request);
        WechatClient.WechatToken token = wechatClient.exchangeCode(code);

        User user = userRepository.findActiveByOpenid(token.openid())
                .map(this::resolveMergedTarget)
                .orElse(null);
        if (user == null) {
            user = registerByWechat(token.openid());
        }
        return loginResponse(user);
    }

    /**
     * 发送短信验证码（演示通道）。
     *
     * <p>同号 60 秒内不重发（429），验证码 5 分钟有效；演示开关打开时把固定码回给前端展示。
     */
    public H5SmsCodeResponse sendSmsCode(H5SmsCodeRequest request) {
        String phone = requirePhone(request == null ? null : request.phone());
        long waitSeconds = smsCodeService.secondsUntilResend(phone);
        if (waitSeconds > 0) {
            throw new BusinessException(429, "验证码发送过于频繁，请 " + waitSeconds + " 秒后再试");
        }
        String code = smsCodeService.issue(phone);
        // TODO 生产：这里改为调用真实短信服务商下发 code，并且绝不把验证码放进响应；
        //  固定码 + demoCode 只是演示通道，上线前必须删掉。
        return new H5SmsCodeResponse(SmsCodeService.CODE_TTL_SECONDS,
                smsProperties.isDemoExpose() ? code : null);
    }

    /**
     * 手机号 + 验证码登录（演示通道）：验证码校验通过后按手机号登录，没有账号则建档。
     *
     * <p>这里同样不做合并：手机号已挂在别的账号上就是那个账号，直接登录它。
     */
    public H5LoginResponse smsLogin(H5SmsLoginRequest request) {
        String phone = requirePhone(request == null ? null : request.phone());
        String code = requireSmsCode(request == null ? null : request.code());
        if (!smsCodeService.verify(phone, code)) {
            // 不区分「没发过」「已过期」「码不对」，避免枚举与试探
            throw new BusinessException(40004, "验证码不正确或已过期");
        }

        User user = userRepository.findActiveByPhone(phone)
                .map(this::resolveMergedTarget)
                .orElse(null);
        if (user == null) {
            user = registerByPhone(phone);
        }
        return loginResponse(user);
    }

    /** 刷新登录态：直接读拦截器写入的当前用户快照（每个请求都按库校验过）。 */
    public H5MeResponse me() {
        H5LoginUser loginUser = H5LoginUserHolder.get();
        if (loginUser == null) {
            throw new H5UnauthorizedException("未登录或登录已失效，请重新登录");
        }
        return new H5MeResponse(toVO(loginUser));
    }

    /* ═══════════════════════ 资料 / 身份绑定 ═══════════════════════ */

    /**
     * 拉取并回填微信昵称头像（snsapi_userinfo 授权）。
     *
     * <p>必须校验「这次授权换出的 openid 就是当前账号已绑的 openid」：否则任何登录用户
     * 拿着别人的 code 就能把别人的昵称头像写进自己账号（身份污染），也会让 profileReady
     * 变成假的已完善。
     */
    public H5ProfileVO updateWechatProfile(H5CodeRequest request) {
        Long tokenUserId = requireH5UserId();
        String code = requireWechatCode(request);

        User current = loadActiveUser(tokenUserId);
        if (isBlank(current.getOpenid())) {
            // 手机号登录来的账号还没绑微信：此时拿到的微信资料没有归属账号，不能直接写进来
            throw new BusinessException(40006, "当前账号尚未绑定微信，请先在「我的」里绑定微信");
        }

        WechatClient.WechatToken token = wechatClient.exchangeCode(code);
        if (!current.getOpenid().equals(token.openid())) {
            throw new BusinessException(40006, "当前账号已绑定其他微信");
        }
        WechatClient.WechatProfile profile = wechatClient.fetchUserInfo(token.accessToken(), token.openid());

        String nickname = isBlank(profile.nickname()) ? current.getNickname() : profile.nickname();
        String avatar = isBlank(profile.avatar()) ? current.getAvatar() : profile.avatar();
        userRepository.updateNicknameAvatar(current.getId(), nickname, isBlank(avatar) ? null : avatar);

        return new H5ProfileVO(nickname, isBlank(avatar) ? "" : avatar, current.getOpenid());
    }

    /**
     * 绑定手机号：号码未被占用则补身份位；已被另一个账号占用则<b>合并</b>（以被占用账号为 target）。
     *
     * <p>为什么以 target 为准：那个账号是这个手机号原来的归属账号，通常注册更早、订单更多；
     * 而且用户接下来本来就要回到那个身份上继续用（契约第三节）。
     *
     * <p>事务 + 行锁：验证码校验通过后锁住当前账号与目标账号，避免两个请求同时把同一身份位
     * 写到不同账号（users.phone 目前不是唯一索引，见 db/alter-user-merge.sql 的待办说明）。
     */
    @Transactional
    public H5BindResult bindPhone(H5BindPhoneRequest request) {
        Long tokenUserId = requireH5UserId();
        String phone = requirePhone(request == null ? null : request.phone());
        String code = requireSmsCode(request == null ? null : request.code());
        if (!smsCodeService.verify(phone, code)) {
            throw new BusinessException(40004, "验证码不正确或已过期");
        }

        User current = lockEffectiveUser(tokenUserId);

        // 同号重复绑定：幂等成功，不报错、不合并、不动订单
        if (phone.equals(text(current.getPhone()))) {
            return new H5BindResult(toVO(current), false, 0);
        }
        // 已有别的手机号又要绑新号：一个账号一个手机号，换号涉及旧号名下订单归属，走客服人工处理
        if (!isBlank(current.getPhone())) {
            throw new BusinessException(40005, "当前账号已绑定其他手机号，换号请联系客服处理");
        }

        User owner = userRepository.findActiveByPhoneForUpdate(phone).orElse(null);
        if (owner == null || owner.getId().equals(current.getId())) {
            // 号码没被占用：只补当前账号的身份位，不新建、不合并
            userRepository.updatePhone(current.getId(), phone);
            current.setPhone(phone);
            return new H5BindResult(toVO(current), false, 0);
        }

        // 号码属于另一个账号 → 以它为 target 合并，当前账号变成影子账号
        int movedOrders = mergeAccounts(owner, current);
        User merged = userRepository.findActiveById(owner.getId()).orElse(owner);
        return new H5BindResult(toVO(merged), true, movedOrders);
    }

    /**
     * 绑定微信：openid 未被占用则补身份位；已被另一个账号占用则合并（以被占用账号为 target）。
     *
     * <p>校验来源是微信签名保证的 code → openid，客户端自称的 openid 不采信。
     */
    @Transactional
    public H5BindResult bindWechat(H5CodeRequest request) {
        Long tokenUserId = requireH5UserId();
        String code = requireWechatCode(request);

        WechatClient.WechatToken token = wechatClient.exchangeCode(code);
        String openid = token.openid();

        User current = lockEffectiveUser(tokenUserId);

        // 同号重复绑定：幂等成功
        if (openid.equals(text(current.getOpenid()))) {
            return new H5BindResult(toVO(current), false, 0);
        }
        // 一个账号一个微信；换绑涉及旧微信名下订单归属，走客服
        if (!isBlank(current.getOpenid())) {
            throw new BusinessException(40006, "当前账号已绑定其他微信，换绑请联系客服处理");
        }

        User owner = userRepository.findActiveByOpenidForUpdate(openid).orElse(null);
        if (owner == null || owner.getId().equals(current.getId())) {
            userRepository.updateOpenid(current.getId(), openid);
            current.setOpenid(openid);
            return new H5BindResult(toVO(current), false, 0);
        }

        int movedOrders = mergeAccounts(owner, current);
        User merged = userRepository.findActiveById(owner.getId()).orElse(owner);
        return new H5BindResult(toVO(merged), true, movedOrders);
    }

    /* ═══════════════════════ 账号合并（契约第三、四节） ═══════════════════════ */

    /**
     * 把 source 并进 target，返回改挂的订单数。
     *
     * <p>调用方必须已经锁住两行（{@link #lockEffectiveUser} + find*ForUpdate），本方法不重复加锁。
     * 顺序不可颠倒：
     * <ol>
     *   <li>迁移身份位，并把 source 对应字段置 NULL —— openid 有唯一索引，两边都留着会冲突；</li>
     *   <li>迁移资料（头像优先真实头像；昵称只在 target 还是占位名时才被覆盖，别把人家的备注名冲掉）；</li>
     *   <li>改挂业务数据（orders.user_id）——<b>漏了这一步就是「用户在另一端下的单不见了」</b>；</li>
     *   <li>最后把 source 标记成影子账号（merged_into / merged_at），不物理删除：订单审计要能追溯，
     *       另一端旧令牌也要能顺着它找回主账号。</li>
     * </ol>
     */
    private int mergeAccounts(User target, User source) {
        Long targetId = target.getId();
        Long sourceId = source.getId();
        if (targetId.equals(sourceId)) {
            return 0;
        }

        // 防御：两边同一种身份位都有值（且不同）时无法无损合并——一个账号只能有一个手机号/微信。
        // 这种数据不该出现在正常流程里（绑定前已校验），遇到就终止而不是静默丢掉一个登录身份。
        boolean openidConflict = !isBlank(source.getOpenid()) && !isBlank(target.getOpenid())
                && !source.getOpenid().equals(target.getOpenid());
        boolean phoneConflict = !isBlank(source.getPhone()) && !isBlank(target.getPhone())
                && !source.getPhone().equals(target.getPhone());
        if (openidConflict || phoneConflict) {
            log.error("账号合并被拒绝：身份位冲突 source={} target={}", sourceId, targetId);
            throw new BusinessException(500, "两个账号的身份信息存在冲突，已终止合并，请联系客服处理");
        }

        // ① 身份位迁移：target 缺的补上；source 的必须置 NULL
        //
        // 顺序不能反：openid 上有唯一索引 uk_users_openid。先给 target 写 openid 时，
        // source 还持有同一个 openid → 直接 Duplicate entry 回滚（本次冒烟测试踩到过）。
        // 必须先把 source 置 NULL 腾出唯一键，再写到 target 上。phone 目前虽非唯一索引，
        // 也按同样顺序处理，未来补 uk_users_phone 时不会变成隐性 bug。
        if (isBlank(target.getOpenid()) && !isBlank(source.getOpenid())) {
            userRepository.updateOpenid(sourceId, null);
            userRepository.updateOpenid(targetId, source.getOpenid());
            target.setOpenid(source.getOpenid());
            source.setOpenid(null);
        }
        if (isBlank(target.getPhone()) && !isBlank(source.getPhone())) {
            userRepository.updatePhone(sourceId, null);
            userRepository.updatePhone(targetId, source.getPhone());
            target.setPhone(source.getPhone());
            source.setPhone(null);
        }

        // ② 资料迁移：头像用真实头像；昵称只在 target 是系统占位名时才覆盖
        String nickname = target.getNickname();
        if (isPlaceholderNickname(nickname) && !isPlaceholderNickname(source.getNickname())) {
            nickname = source.getNickname();
        }
        String avatar = isBlank(target.getAvatar()) ? source.getAvatar() : target.getAvatar();
        String avatarToStore = isBlank(avatar) ? null : avatar;
        if (!Objects.equals(nickname, target.getNickname())
                || !Objects.equals(avatarToStore, target.getAvatar())) {
            userRepository.updateNicknameAvatar(targetId, nickname, avatarToStore);
        }

        // ③ 业务数据迁移：订单（订单下的价格明细/事件/支付/退款都靠 order_id 挂在订单上，自动跟着走）
        int movedOrders = userRepository.moveOrders(sourceId, targetId);

        // ④ 影子账号留痕
        userRepository.markMerged(sourceId, targetId);
        log.info("账号合并完成 source={} target={} movedOrders={}", sourceId, targetId, movedOrders);
        return movedOrders;
    }

    /* ═══════════════════════ 内部工具 ═══════════════════════ */

    /** H5 令牌登录后是否合并了另一个账号——登录通道不合并，恒 false（字段保留对齐前端契约）。 */
    private H5LoginResponse loginResponse(User user) {
        return new H5LoginResponse(jwtUtil.generateH5UserToken(user.getId()), toVO(user), false);
    }

    /**
     * 顺着 merged_into 找主账号（登录路径，无锁）。
     *
     * <p>按身份位查到的本来就是主账号；这里只是兜底历史脏数据（影子账号还挂着身份位的情况），
     * 找不到主账号时退回当前账号，不让登录凭空失败。
     */
    private User resolveMergedTarget(User user) {
        User current = user;
        for (int depth = 0; depth < MAX_MERGE_DEPTH; depth++) {
            Long targetId = current.getMergedInto();
            if (targetId == null) {
                return current;
            }
            User target = userRepository.findById(targetId).orElse(null);
            if (target == null || target.getDeleted() == null || target.getDeleted() != 0) {
                log.warn("账号 {} 的合并目标 {} 不可用，退回原账号", current.getId(), targetId);
                return user;
            }
            current = target;
        }
        return current;
    }

    /**
     * 取当前登录账号并加行锁；若令牌指向影子账号（合并前签发的旧令牌），重指向主账号。
     *
     * <p>必须锁行：绑定/合并是「读-判断-写」的组合操作，并发下两个请求会各自读到
     * 「手机号没人占用」然后把同一号码写到不同账号。
     */
    private User lockEffectiveUser(Long tokenUserId) {
        Long currentId = tokenUserId;
        for (int depth = 0; depth < MAX_MERGE_DEPTH; depth++) {
            User user = userRepository.findByIdForUpdate(currentId).orElse(null);
            if (user == null || user.getDeleted() == null || user.getDeleted() != 0) {
                throw new H5UnauthorizedException("账号不存在或已注销，请重新登录");
            }
            Long targetId = user.getMergedInto();
            if (targetId == null) {
                return user;
            }
            currentId = targetId;
        }
        throw new H5UnauthorizedException("账号状态异常，请重新登录");
    }

    /** 按主键取有效账号（未删除、非影子）；状态已变化时按登录失效处理。 */
    private User loadActiveUser(Long userId) {
        return userRepository.findById(userId)
                .filter(u -> u.getDeleted() != null && u.getDeleted() == 0 && u.getMergedInto() == null)
                .orElseThrow(() -> new H5UnauthorizedException("账号状态已变化，请重新登录"));
    }

    /** 微信首次登录建档：昵称用「微信用户_」+ openid 后 4 位，头像留空（等 snsapi_userinfo 授权回填）。 */
    private User registerByWechat(String openid) {
        String suffix = openid.length() > 4 ? openid.substring(openid.length() - 4) : openid;
        try {
            long id = userRepository.insert(openid, WECHAT_NICKNAME_PREFIX + suffix, null, null);
            return loadNewUser(id);
        } catch (DuplicateKeyException e) {
            // 同一 openid 并发首次登录：唯一索引 uk_users_openid 挡住重复建档，回查已有账号即可
            log.info("openid 并发建档命中唯一索引，改为登录已存在账号");
            return userRepository.findActiveByOpenid(openid)
                    .orElseThrow(() -> new BusinessException(500, "创建账号失败，请重试"));
        }
    }

    /** 手机号首次登录建档：昵称用「用户」+ 号码后 4 位，头像留空。 */
    private User registerByPhone(String phone) {
        String suffix = phone.length() > 4 ? phone.substring(phone.length() - 4) : phone;
        // TODO users.phone 目前不是唯一索引：极端并发下同号可能建出两行，
        //  生产前按 db/alter-user-merge.sql 的说明清脏数据并补唯一索引。
        long id = userRepository.insert(null, PHONE_NICKNAME_PREFIX + suffix, null, phone);
        return loadNewUser(id);
    }

    private User loadNewUser(long id) {
        return userRepository.findActiveById(id)
                .orElseThrow(() -> new BusinessException(500, "创建账号失败，请重试"));
    }

    /** 当前登录用户 id（由 H5AuthInterceptor 保证已写入上下文）。 */
    private Long requireH5UserId() {
        H5LoginUser loginUser = H5LoginUserHolder.get();
        if (loginUser == null) {
            throw new H5UnauthorizedException("未登录或登录已失效，请重新登录");
        }
        return loginUser.getUserId();
    }

    private static String requireWechatCode(H5CodeRequest request) {
        String code = request == null ? "" : text(request.code());
        if (code.isEmpty()) {
            throw new BusinessException(40001, "缺少微信授权 code（请重新发起微信授权）");
        }
        if (code.length() > 512) {
            throw new BusinessException(40001, "微信授权 code 格式不正确（请重新发起微信授权）");
        }
        return code;
    }

    private static String requirePhone(String raw) {
        String phone = text(raw);
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException(40002, "请输入正确的手机号");
        }
        return phone;
    }

    private static String requireSmsCode(String raw) {
        String code = text(raw);
        if (code.isEmpty()) {
            throw new BusinessException(40003, "请输入验证码");
        }
        return code;
    }

    /** 占位昵称判定：空 /「微信用户_」开头 /「用户」+ 4 位数字。占位名才允许被合并覆盖。 */
    private static boolean isPlaceholderNickname(String nickname) {
        if (isBlank(nickname)) {
            return true;
        }
        String name = nickname.trim();
        return name.startsWith(WECHAT_NICKNAME_PREFIX)
                || name.matches(PHONE_NICKNAME_PREFIX + "\\d{4}");
    }

    private H5UserVO toVO(User user) {
        String avatar = text(user.getAvatar());
        return new H5UserVO(
                String.valueOf(user.getId()),
                text(user.getNickname()),
                avatar,
                text(user.getPhone()),
                text(user.getOpenid()),
                !avatar.isEmpty());
    }

    private H5UserVO toVO(H5LoginUser user) {
        String avatar = text(user.getAvatar());
        return new H5UserVO(
                String.valueOf(user.getUserId()),
                text(user.getNickname()),
                avatar,
                text(user.getPhone()),
                text(user.getOpenid()),
                !avatar.isEmpty());
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
