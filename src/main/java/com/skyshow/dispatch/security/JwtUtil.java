package com.skyshow.dispatch.security;

import com.skyshow.dispatch.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 生成与解析（jjwt 0.12.x，显式 HS256 对称签名）。
 *
 * <p>本类承载<b>两种互不相同的令牌</b>，靠 claim {@code typ} 区分：
 * <ul>
 *   <li><b>管理端令牌</b>：subject = {@code admin_users.id}，附带 username/realName/role，
 *       <b>不带 typ</b>——保持历史格式与语义完全不变（既有 web 端与线上令牌都按此签发）；</li>
 *   <li><b>用户端令牌</b>：subject = {@code users.id}，只带 {@code typ=user}。
 *       故意不塞昵称/手机号等资料：一个请求只查一次库就能拿到最新资料，
 *       也避免把手机号这类敏感信息写进可被前端解出的 payload。</li>
 * </ul>
 *
 * <p><b>安全要点</b>：两类令牌共用同一把密钥，因此「谁校验谁」必须显式区分：
 * 用户端令牌的 subject（users.id）若被管理端拦截器当成 admin_users.id 去查库，
 * 两边 id 撞号时普通 C 端用户可直接冒充管理员。解析入口因此拆成
 * {@link #toLoginUser(Claims)}（管理端，拒绝 typ=user）与
 * {@link #toH5UserId(Claims)}（用户端，只接受 typ=user），相关拦截器再各做一次显式检查。
 *
 * <p>claim 只是签发时的快照，不是可信身份：账号状态、是否被合并一律以数据库为准
 * （两个拦截器每个请求都按 id 查库）。
 */
@Component
public class JwtUtil {

    /** 令牌类型 claim 名。管理端令牌刻意不带该 claim，保持历史格式。 */
    public static final String CLAIM_TYPE = "typ";

    /** 用户端令牌的 typ 取值（subject 为 users.id）。 */
    public static final String TYPE_H5_USER = "user";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtUtil(JwtProperties properties) {
        this.properties = properties;
        // HS256 要求密钥至少 256 bit（32 字节）
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /** 为指定登录人生成管理端 token（格式保持不变，不带 typ claim）。 */
    public String generateToken(LoginUser user) {
        long now = System.currentTimeMillis();
        long expiration = now + properties.getExpireMinutes() * 60_000L;
        return Jwts.builder()
                .subject(String.valueOf(user.getAdminId()))
                .claim("username", user.getUsername())
                .claim("realName", user.getRealName())
                .claim("role", user.getRole())
                .issuedAt(new Date(now))
                .expiration(new Date(expiration))
                // 显式指定算法：signWith(SecretKey) 会按密钥长度自动选 HS384/HS512，
                // 导致注释写 HS256、实际签出 HS384。算法必须写死，避免换密钥长度时悄悄换算法。
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 为 C 端用户签发 H5 令牌：subject = users.id，claim typ=user。
     *
     * <p>有效期沿用 {@code app.jwt.expire-minutes}：演示阶段 H5 与后台共用一套时长配置，
     * 后续若要「H5 长期免登」再单独加配置项，不在这里提前分叉。
     */
    public String generateH5UserToken(Long userId) {
        long now = System.currentTimeMillis();
        long expiration = now + properties.getExpireMinutes() * 60_000L;
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_TYPE, TYPE_H5_USER)
                .issuedAt(new Date(now))
                .expiration(new Date(expiration))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 校验并解析 token 为 Claims，失败抛 JwtException（过期、签名错误、格式非法等）。 */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** claims 是否为 H5 用户端令牌。 */
    public boolean isH5UserToken(Claims claims) {
        return TYPE_H5_USER.equals(claims.get(CLAIM_TYPE, String.class));
    }

    /**
     * 管理端令牌解析：把 claims 还原成 {@link LoginUser}。
     *
     * <p>typ=user 的令牌一律拒绝（双保险）：这个入口只属于管理端，用户端令牌的 subject
     * 与 admin_users.id 是不同域的自增值，混用等于把 id 撞号变成提权路径。
     */
    public LoginUser toLoginUser(Claims claims) {
        if (isH5UserToken(claims)) {
            throw new UnsupportedJwtException("用户端令牌不能用于管理端接口");
        }
        return new LoginUser(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                claims.get("realName", String.class),
                claims.get("role", String.class)
        );
    }

    /** H5 用户端令牌解析：必须是 typ=user 且 subject 可解析为 users.id。 */
    public Long toH5UserId(Claims claims) {
        if (!isH5UserToken(claims)) {
            throw new UnsupportedJwtException("不是用户端令牌");
        }
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new UnsupportedJwtException("用户端令牌 subject 非法");
        }
    }
}
