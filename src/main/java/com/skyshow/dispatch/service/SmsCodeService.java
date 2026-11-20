package com.skyshow.dispatch.service;

import com.skyshow.dispatch.config.SmsProperties;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 短信验证码存储（进程内，演示通道）。
 *
 * <p>口径（与 H5 端契约一致）：
 * <ul>
 *   <li>验证码 5 分钟有效，验过一次即作废（一次性），过期即不可用；</li>
 *   <li>同一手机号 60 秒内不重发，防刷、也避免用户连点产生多条短信；</li>
 *   <li>当前<b>不接真实短信服务商</b>，验证码固定取配置 {@code app.sms.demo-code}；
 *       demo 码只用于本地联调/演示。</li>
 * </ul>
 *
 * <p>TODO（生产前必须补齐，演示阶段刻意不做）：
 * <ol>
 *   <li>接入阿里云 / 腾讯云短信，真正下发随机 6 位码；固定码逻辑整体删除；</li>
 *   <li>验证码只存哈希（如 SHA-256 + 手机号盐），不存明文；</li>
 *   <li>风控：同手机号日上限、同 IP 频控、异常号码黑名单，必要时加图形验证码；</li>
 *   <li>改为 Redis 存储，支持多实例部署——进程内 Map 在多实例下各存一份，
 *       用户请求打到另一台机器就会「验证码错误」。</li>
 * </ol>
 */
@Service
public class SmsCodeService {

    /** 验证码有效期（秒）：H5 契约的 5 分钟。 */
    public static final int CODE_TTL_SECONDS = 300;

    /** 同一手机号重发间隔（秒）。 */
    public static final int RESEND_INTERVAL_SECONDS = 60;

    /** 手机号桶数量防御上限：恶意构造大量号码时清理过期桶，避免内存无界增长。 */
    private static final int MAX_PHONES = 10_000;

    private final SmsProperties smsProperties;

    /** key=手机号，value=验证码 + 过期时间 + 下发时间。 */
    private final Map<String, CodeEntry> codes = new ConcurrentHashMap<>();

    public SmsCodeService(SmsProperties smsProperties) {
        this.smsProperties = smsProperties;
    }

    /**
     * 生成并记录验证码，返回本次下发的码（演示阶段固定）。
     *
     * <p>演示固定码为空或空白时回退 123456：配置写错时宁可本地能登录并留痕，
     * 也不要出现「永远校验不过」的黑盒。
     */
    public String issue(String phone) {
        long now = System.currentTimeMillis();
        String code = normalizeDemoCode();
        if (codes.size() > MAX_PHONES) {
            cleanup(now);
        }
        codes.put(phone, new CodeEntry(code, now + CODE_TTL_SECONDS * 1000L, now));
        return code;
    }

    /**
     * 距离允许重发还有多少秒；0 表示可以立即发送。
     */
    public long secondsUntilResend(String phone) {
        CodeEntry entry = codes.get(phone);
        if (entry == null) {
            return 0;
        }
        long elapsedMillis = System.currentTimeMillis() - entry.issuedAt();
        long remainMillis = RESEND_INTERVAL_SECONDS * 1000L - elapsedMillis;
        if (remainMillis <= 0) {
            return 0;
        }
        return (remainMillis + 999) / 1000;
    }

    /**
     * 校验验证码。校验通过即作废（一次性）；错误、过期、不存在都返回 false，
     * 由调用方统一转成 40004，不区分「没发过」和「码不对」，避免枚举。
     */
    public boolean verify(String phone, String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        CodeEntry entry = codes.get(phone);
        if (entry == null) {
            return false;
        }
        if (System.currentTimeMillis() > entry.expireAt()) {
            codes.remove(phone);
            return false;
        }
        if (!entry.code().equals(input.trim())) {
            return false;
        }
        codes.remove(phone);
        return true;
    }

    /** 清理已过期的桶（超过容量上限时才做，避免每次下发都 O(n) 扫描）。 */
    private void cleanup(long now) {
        codes.entrySet().removeIf(e -> now > e.getValue().expireAt());
    }

    private String normalizeDemoCode() {
        String configured = smsProperties.getDemoCode();
        if (configured == null || configured.isBlank()) {
            return "123456";
        }
        return configured.trim();
    }

    /** 一条内存验证码记录。 */
    private record CodeEntry(String code, long expireAt, long issuedAt) {
    }
}
