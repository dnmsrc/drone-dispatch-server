package com.skyshow.dispatch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信公众号网页授权配置，绑定 profile 配置（application-dev.yml / application-prod.yml）中前缀 {@code app.wechat} 的内容。
 *
 * <p><b>AppSecret 的存放原则</b>：只允许来自环境变量 / 部署配置（{@code WX_APP_SECRET}），
 * 仓库里只留空占位。原因：code 换 openid 必须用 AppSecret，一旦泄露等于任何人都能
 * 伪造任意用户的微信登录。配置项读不到时 {@link #isConfigured()} 为 false，
 * 微信相关接口返回明确业务错误，不会 NPE，也不会带着空 secret 去请求微信。
 */
@Component
@ConfigurationProperties(prefix = "app.wechat")
public class WechatProperties {

    /** 微信登录总开关，默认关闭：未申请公众号 / 本地演示时直接关闭，避免误用把 code 发到微信。 */
    private boolean enabled = false;

    /** 公众号 AppID（可公开，但仍走配置便于多环境切换）。 */
    private String appId;

    /** 公众号 AppSecret：只允许环境变量注入，禁止提交进 Git。 */
    private String appSecret;

    /** 微信开放接口域名；留成配置项便于本地代理 / 联调时替换，生产用官方域名。 */
    private String apiBaseUrl = "https://api.weixin.qq.com";

    /** 开关打开且 AppID / AppSecret 都已配置，才允许真正调用微信接口。 */
    public boolean isConfigured() {
        return enabled && hasText(appId) && hasText(appSecret);
    }

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getApiBaseUrl() {
        return apiBaseUrl;
    }

    public void setApiBaseUrl(String apiBaseUrl) {
        this.apiBaseUrl = apiBaseUrl;
    }
}
