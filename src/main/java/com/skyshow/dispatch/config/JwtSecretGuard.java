package com.skyshow.dispatch.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * JWT 密钥启动闸门：把「默认密钥上线」这类配置事故挡在启动阶段，而不是等被人伪造令牌才发现。
 *
 * <p>规则：
 * <ol>
 *   <li>密钥为空或不足 32 字节 → 直接拒绝启动（HS256 要求 256 bit，弱密钥等于可被爆破）；</li>
 *   <li>prod / production profile 下仍使用仓库内置默认值 → 拒绝启动。默认值写在公开仓库里，
 *       等于任何人拿到代码就能自签管理员令牌；</li>
 *   <li>非生产环境使用默认值 → 只打 WARN，保留本地开发零配置的便利。</li>
 * </ol>
 *
 * <p>生产部署必须通过环境变量 {@code APP_JWT_SECRET} 注入至少 32 字节的随机值。
 */
@Component
public class JwtSecretGuard {

    private static final Logger log = LoggerFactory.getLogger(JwtSecretGuard.class);

    /**
     * 与 application-dev.yml 中 {@code app.jwt.secret} 的开发默认值保持一致。
     * 这个字符串出现在公开仓库里，因此它只能用于本地开发，绝不能作为生产密钥。
     */
    static final String DEV_DEFAULT_SECRET = "dev-only-skyshow-drone-dispatch-jwt-secret-key-0123456789";

    /** HS256 的最小密钥长度（字节） */
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties jwtProperties;
    private final Environment environment;

    public JwtSecretGuard(JwtProperties jwtProperties, Environment environment) {
        this.jwtProperties = jwtProperties;
        this.environment = environment;
    }

    @PostConstruct
    public void checkSecret() {
        String secret = jwtProperties.getSecret() == null ? "" : jwtProperties.getSecret().trim();
        if (secret.isEmpty()) {
            throw new IllegalStateException(
                    "app.jwt.secret 不能为空：请通过环境变量 APP_JWT_SECRET 注入至少 32 字节的签名密钥");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.jwt.secret 至少需要 32 字节（HS256 要求 256 bit），当前长度不足");
        }

        boolean usingDevDefault = DEV_DEFAULT_SECRET.equals(secret);
        if (isProdProfile()) {
            if (usingDevDefault) {
                throw new IllegalStateException(
                        "检测到生产 profile 仍在使用仓库内置的默认 JWT 密钥。默认值公开可查，等于后台失守："
                                + "请设置环境变量 APP_JWT_SECRET（至少 32 字节随机值）后重启");
            }
            log.info("JWT 密钥来自外部注入（非默认值），生产密钥检查通过");
            return;
        }
        if (usingDevDefault) {
            log.warn("当前使用仓库内置的默认 JWT 密钥（仅限本地开发）；部署前必须用环境变量 APP_JWT_SECRET 覆盖");
        }
    }

    private boolean isProdProfile() {
        return Arrays.stream(environment.getActiveProfiles())
                .map(p -> p == null ? "" : p.trim().toLowerCase())
                .anyMatch(p -> p.equals("prod") || p.equals("production"));
    }
}