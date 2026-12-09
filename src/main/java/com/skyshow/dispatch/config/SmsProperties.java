package com.skyshow.dispatch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 短信验证码（演示通道）配置，绑定 profile 配置（application-dev.yml / application-prod.yml）中前缀 {@code app.sms} 的内容。
 *
 * <p>阶段说明：当前不接真实短信服务商，验证码在服务端内存里固定为 {@code demo-code}，
 * 只用于本地联调与演示。{@code demoExpose=true} 时 {@code /sms/code} 会把固定码回给前端
 * 展示（H5 演示页据此提示「验证码固定为 123456」）；<b>生产环境必须置 false</b>，
 * 并接入真实服务商（见 SmsCodeService 顶部 TODO）。
 */
@Component
@ConfigurationProperties(prefix = "app.sms")
public class SmsProperties {

    /** 演示固定验证码，默认 123456。 */
    private String demoCode = "123456";

    /** 是否把固定码透出在 /sms/code 响应里（仅演示环境开启）。 */
    private boolean demoExpose = true;

    public String getDemoCode() {
        return demoCode;
    }

    public void setDemoCode(String demoCode) {
        this.demoCode = demoCode;
    }

    public boolean isDemoExpose() {
        return demoExpose;
    }

    public void setDemoExpose(boolean demoExpose) {
        this.demoExpose = demoExpose;
    }
}
