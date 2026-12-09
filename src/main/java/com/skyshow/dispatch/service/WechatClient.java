package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.config.WechatProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * 微信公众号网页授权客户端：code → openid → 用户昵称头像。
 *
 * <p><b>为什么必须由后端调</b>：换 openid 需要 AppSecret。AppSecret 一旦出现在 H5 产物里，
 * 任何人都能伪造任意用户的登录；微信开放接口也不允许浏览器跨域直接调。
 *
 * <p><b>技术选型</b>：Spring 自带的 {@link RestClient} + JDK 内置 {@link HttpClient}
 * 作为请求工厂（连接 5s / 读 10s 超时），不引入任何新依赖（pom 未改）。
 * JSON 解析用 Spring Boot 4 已带上的 Jackson 3（{@code tools.jackson.*}）。
 *
 * <p><b>微信接口的坑（都在这里收口）</b>：
 * <ol>
 *   <li>微信错误走 HTTP 200 + body.errcode，不看 errcode 会把错误当成功；
 *       code 是一次性的、5 分钟过期，重复使用会拿到 40163，过期拿到 40029；</li>
 *   <li>部分接口/网关回 {@code Content-Type: text/plain}（或不带 charset 的 application/json），
 *       RestClient 会按 Content-Type 选转换器、String 又默认按 ISO-8859-1 解码，
 *       中文昵称会直接变乱码。这里统一取 byte[] 再显式按 UTF-8 解码并自己解析 JSON；</li>
 *   <li>snsapi_base（登录静默授权）只拿得到 openid，<b>拿不到昵称头像</b>；
 *       昵称头像必须另外走 snsapi_userinfo 授权（见 {@link #fetchUserInfo}）；</li>
 *   <li>AppSecret 只出现在请求参数里，<b>不写日志、不进任何响应</b>。</li>
 * </ol>
 */
@Service
public class WechatClient {

    private static final Logger log = LoggerFactory.getLogger(WechatClient.class);

    /** 微信开放接口的常见错误码（仅用于把提示写清楚，安全上不依赖它们）。 */
    private static final int ERR_INVALID_APPID = 40013;
    private static final int ERR_INVALID_SECRET = 40125;
    private static final int ERR_INVALID_APPID_SECRET = 41004;
    private static final int ERR_INVALID_CODE = 40029;
    private static final int ERR_CODE_USED = 40163;
    private static final int ERR_ACCESS_TOKEN_EXPIRED = 42001;
    private static final int ERR_ACCESS_TOKEN_INVALID = 40001;

    private final WechatProperties wechatProperties;

    private final RestClient restClient;

    /**
     * 微信响应历史上出现过 text/plain，这里统一自己解析 JSON，
     * 避免依赖 RestClient 按响应头选转换器的行为。
     */
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public WechatClient(WechatProperties wechatProperties) {
        this.wechatProperties = wechatProperties;
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // 微信接口偶发慢响应；不设读超时会让 Tomcat 线程一直挂着
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** code 换出的微信身份。accessToken 只在需要拉用户资料时使用，不外传。 */
    public record WechatToken(String openid, String accessToken) {
    }

    /** 用户资料（snsapi_userinfo）。avatar 对应微信的 headimgurl（0/64/132/132 尺寸，这里取默认 0）。 */
    public record WechatProfile(String openid, String nickname, String avatar) {
    }

    /**
     * 用网页授权 code 换 openid（snsapi_base / snsapi_userinfo 通用）。
     *
     * @throws BusinessException 服务端未配置微信、微信返回 errcode、网络失败等
     */
    public WechatToken exchangeCode(String code) {
        requireConfigured();
        // AppSecret 只在后端使用：日志与异常信息里都不出现它的值
        String raw = getJsonBody("/sns/oauth2/access_token"
                        + "?appid={appid}&secret={secret}&code={code}&grant_type=authorization_code",
                wechatProperties.getAppId(), wechatProperties.getAppSecret(), code);
        Map<String, Object> body = parse(raw);
        checkWechatError(body, "微信授权换取 openid");

        String openid = text(body.get("openid"));
        String accessToken = text(body.get("access_token"));
        if (openid.isEmpty() || accessToken.isEmpty()) {
            // 走到这里说明微信返回 200 但结构不符合预期，按授权失败处理，不猜默认值
            throw new BusinessException(40001, "微信授权返回数据不完整（缺少 openid/access_token），请重新发起微信授权");
        }
        return new WechatToken(openid, accessToken);
    }

    /**
     * 用 snsapi_userinfo 授权的 access_token 拉昵称头像。
     *
     * <p>这是「补资料」而不是「登录」：snsapi_base 静默授权拿不到昵称头像，用户必须在
     * 「我的」里主动再授权一次（微信这一档才会真的弹授权框）。
     *
     * @throws BusinessException access_token 失效、微信返回 errcode 等
     */
    public WechatProfile fetchUserInfo(String accessToken, String openid) {
        requireConfigured();
        String raw = getJsonBody("/sns/userinfo?access_token={accessToken}&openid={openid}&lang=zh_CN",
                accessToken, openid);
        Map<String, Object> body = parse(raw);
        checkWechatError(body, "获取微信昵称头像");

        String returnedOpenid = text(body.get("openid"));
        if (!returnedOpenid.isEmpty() && !returnedOpenid.equals(openid)) {
            // 拿到的资料不属于当前授权身份：宁可失败，也不能把别人的昵称头像回填到本账号
            log.warn("微信 userinfo 返回的 openid 与授权身份不一致，已拒绝回填");
            throw new BusinessException(40001, "微信资料与当前授权身份不一致，请重新发起微信授权");
        }
        return new WechatProfile(openid, text(body.get("nickname")), text(body.get("headimgurl")));
    }

    /** 配置闸门：未开启 / 未配置时给出明确业务错误，绝不带着空 appid/secret 去请求微信。 */
    private void requireConfigured() {
        if (!wechatProperties.isEnabled()) {
            throw new BusinessException(500,
                    "服务端未开启微信登录（app.wechat.enabled=false），演示阶段请使用手机号验证码通道");
        }
        if (isBlank(wechatProperties.getAppId()) || isBlank(wechatProperties.getAppSecret())) {
            throw new BusinessException(500,
                    "服务端未配置微信 AppID/AppSecret（环境变量 WX_APP_ID / WX_APP_SECRET），暂时无法使用微信授权");
        }
    }

    /** GET 微信接口并返回原始文本；URI 模板变量由 RestClient 负责 URL 编码。 */
    private String getJsonBody(String pathAndQueryTemplate, Object... uriVariables) {
        String url = wechatProperties.getApiBaseUrl() + pathAndQueryTemplate;
        try {
            // 取 byte[] 而不是 String：微信部分接口回 text/plain 且不带 charset，
            // String 转换器会按默认 ISO-8859-1 解码，中文昵称直接变乱码（冒烟测试踩到过）。
            // 字节自己按 UTF-8 解码才稳，同时也不依赖响应头选转换器（微信业务错误是
            // HTTP 200 + body.errcode，不能因为响应头奇怪就当成功）。
            byte[] raw = restClient.get().uri(url, uriVariables).retrieve().body(byte[].class);
            if (raw == null || raw.length == 0) {
                throw new BusinessException(500, "微信接口返回为空，请稍后再试");
            }
            return new String(raw, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            // 日志只打路径模板（含 {code} 占位符），不会把 secret / code 明文落盘
            log.error("调用微信接口失败 path={}：{}", pathAndQueryTemplate, e.getMessage());
            throw new BusinessException(500, "调用微信接口失败，请稍后再试");
        }
    }

    /** 解析微信响应 JSON（Jackson 3 的异常是 unchecked，这里仍显式兜底成业务错误）。 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parse(String raw) {
        try {
            return (Map<String, Object>) jsonMapper.readValue(raw, Map.class);
        } catch (JacksonException e) {
            log.error("微信接口返回非 JSON：{}", raw);
            throw new BusinessException(500, "微信接口返回格式异常，请稍后再试");
        }
    }

    /**
     * 微信业务错误判定：HTTP 200 也可能是错误，必须看 errcode。
     *
     * <p>错误码分两类处理：
     * <ul>
     *   <li>配置类（AppID/AppSecret 错误）→ 500，提示运维，用户重试没用；</li>
     *   <li>授权类（code 无效/已用/过期、access_token 失效）→ 40001，提示用户重新发起授权。</li>
     * </ul>
     */
    private void checkWechatError(Map<String, Object> body, String action) {
        Integer errcode = intValue(body.get("errcode"));
        if (errcode == null || errcode == 0) {
            return;
        }
        String errmsg = text(body.get("errmsg"));
        log.warn("微信接口 {} 返回错误：errcode={} errmsg={}", action, errcode, errmsg);

        if (errcode == ERR_INVALID_APPID || errcode == ERR_INVALID_SECRET
                || errcode == ERR_INVALID_APPID_SECRET) {
            throw new BusinessException(500,
                    "微信 AppID/AppSecret 配置不正确（errcode=" + errcode + "），请联系管理员");
        }
        if (errcode == ERR_INVALID_CODE || errcode == ERR_CODE_USED
                || errcode == ERR_ACCESS_TOKEN_EXPIRED || errcode == ERR_ACCESS_TOKEN_INVALID) {
            // code 一次性且 5 分钟过期；access_token 默认 2 小时有效，过期后需要重新授权
            throw new BusinessException(40001,
                    "微信授权已失效或已被使用，请重新发起微信授权（errcode=" + errcode + "）");
        }
        throw new BusinessException(40001, "微信授权失败（errcode=" + errcode + "）："
                + (errmsg.isEmpty() ? "请重新发起微信授权" : errmsg));
    }

    private static Integer intValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(text(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
