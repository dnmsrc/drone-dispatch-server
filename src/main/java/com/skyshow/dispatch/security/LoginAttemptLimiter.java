package com.skyshow.dispatch.security;

import com.skyshow.dispatch.config.SecurityProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流（进程内滑动窗口，账号 + IP 维度）。
 *
 * <p>为什么要有：此前连续 20 次错误密码在约 1.1 秒内全部返回 401，无锁定、无限流、无验证码，
 * 可被在线撞库（测试报告 BE-09）。这里按「用户名 + 客户端 IP」统计窗口内的失败次数，
 * 达到上限后在该窗口内直接拒绝，成功登录即清零。
 *
 * <p>边界说明：
 * <ul>
 *   <li>进程内实现，只覆盖单实例。多实例部署需换 Redis 等共享计数，否则每台各自计数；</li>
 *   <li>按用户名分桶，不会因他人攻击同一账号而锁住其他账号；IP 参与分桶，避免一个 IP
 *       打满所有账号（同时也会让共用出口 IP 的多个用户共享额度，这是可用性与安全的取舍）；</li>
 *   <li>这里只做防护，不改变 401「用户名或密码错误」的统一提示，避免账号枚举。</li>
 * </ul>
 */
@Component
public class LoginAttemptLimiter {

    /** key 数量防御上限：恶意构造大量用户名时清掉过期桶，避免内存无界增长 */
    private static final int MAX_KEYS = 10_000;

    private final Map<String, Deque<Long>> failures = new ConcurrentHashMap<>();

    private final SecurityProperties securityProperties;

    public LoginAttemptLimiter(SecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    /** 限流是否开启（login-max-failures <= 0 视为关闭） */
    public boolean isEnabled() {
        return securityProperties.getLoginMaxFailures() > 0;
    }

    /**
     * 距离解锁还剩多少秒；0 表示未锁定。
     *
     * <p>判定口径：窗口内失败次数 ≥ 上限即锁定，解锁时间 = 最早那次失败 + 窗口长度。
     */
    public long secondsUntilUnlock(String key) {
        if (!isEnabled() || key == null) {
            return 0;
        }
        Deque<Long> deque = failures.get(key);
        if (deque == null) {
            return 0;
        }
        long now = System.currentTimeMillis();
        synchronized (deque) {
            prune(deque, now - windowMillis());
            if (deque.size() < maxFailures()) {
                return 0;
            }
            Long oldest = deque.peekFirst();
            if (oldest == null) {
                return 0;
            }
            long freeAt = oldest + windowMillis();
            return Math.max(1, (freeAt - now + 999) / 1000);
        }
    }

    /** 记录一次失败（窗口内） */
    public void recordFailure(String key) {
        if (!isEnabled() || key == null) {
            return;
        }
        if (failures.size() > MAX_KEYS) {
            cleanup();
        }
        Deque<Long> deque = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (deque) {
            prune(deque, now - windowMillis());
            deque.addLast(now);
        }
    }

    /** 成功登录后清零该 key 的失败记录 */
    public void clear(String key) {
        if (key != null) {
            failures.remove(key);
        }
    }

    private long windowMillis() {
        return Math.max(1, securityProperties.getLoginWindowMinutes()) * 60_000L;
    }

    private int maxFailures() {
        return securityProperties.getLoginMaxFailures();
    }

    private void prune(Deque<Long> deque, long windowStart) {
        Long head;
        while ((head = deque.peekFirst()) != null && head < windowStart) {
            deque.pollFirst();
        }
    }

    /** 桶数量超限时清理：只移除窗口内已无失败记录的桶 */
    private void cleanup() {
        long windowStart = System.currentTimeMillis() - windowMillis();
        failures.entrySet().removeIf(entry -> {
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                prune(deque, windowStart);
                return deque.isEmpty();
            }
        });
    }
}