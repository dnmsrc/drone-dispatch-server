package com.skyshow.dispatch.service;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.common.ConfigKeys;
import com.skyshow.dispatch.dto.payment.PaymentConfigUpdateRequest;
import com.skyshow.dispatch.dto.payment.PaymentConfigVO;
import com.skyshow.dispatch.repository.SysConfigRepository;
import com.skyshow.dispatch.security.LoginUser;
import com.skyshow.dispatch.security.LoginUserHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * 支付配置服务：本期只管「支付时限」一个标量。
 *
 * <p>边界：不含任何计价字段；在线支付渠道开关、对公收款账户待正式支付模块再开放。
 * 权限：读登录即可，写仅 ADMIN。
 */
@Service
public class PaymentConfigService {

    private static final Logger log = LoggerFactory.getLogger(PaymentConfigService.class);

    private static final String ROLE_ADMIN = "ADMIN";

    /** 支付时限约束（对齐原型）与缺省值 */
    private static final int MIN_EXPIRE = 1;
    private static final int MAX_EXPIRE = 120;
    private static final int DEFAULT_EXPIRE = 15;

    private final SysConfigRepository configRepository;

    public PaymentConfigService(SysConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    /** 读支付时限（sys_config 缺失或非法时给默认值 15 分钟） */
    public PaymentConfigVO getConfig() {
        return new PaymentConfigVO(readExpire());
    }

    /** 保存支付时限，仅 ADMIN；必须是 1-120 的整数分钟 */
    public void updateConfig(PaymentConfigUpdateRequest request) {
        requireAdmin();
        if (request == null || request.payExpireMinutes() == null) {
            throw new BusinessException(400, "支付时限不能为空");
        }
        int minutes = requireWholeMinutes(request.payExpireMinutes());
        configRepository.upsertValue(ConfigKeys.PAY_EXPIRE_MINUTES, String.valueOf(minutes));
    }

    /**
     * 校验支付时限是整数分钟且落在 1-120：DTO 用 BigDecimal 接原值，
     * 让 1.5 这类小数返回 400，而不是被 Jackson 截断成 1 后「保存成功、值与输入不一致」。
     */
    private int requireWholeMinutes(BigDecimal raw) {
        BigDecimal value = raw.stripTrailingZeros();
        if (value.scale() > 0) {
            throw new BusinessException(400, "支付时限需为整数分钟（当前 " + raw.toPlainString() + "）");
        }
        if (value.compareTo(BigDecimal.valueOf(MIN_EXPIRE)) < 0
                || value.compareTo(BigDecimal.valueOf(MAX_EXPIRE)) > 0) {
            throw new BusinessException(400, "支付时限需在 " + MIN_EXPIRE + "-" + MAX_EXPIRE + " 分钟之间");
        }
        return value.intValueExact();
    }

    /** 供订单等其它服务读取当前支付时限（造单计算 expire_at 用），不暴露给 Controller 之外的写能力 */
    public int currentPayExpireMinutes() {
        return readExpire();
    }

    /**
     * 读支付时限：配置缺失 / 被人工改脏（非整数）时回退默认值并告警，而不是让读接口 500。
     * 读路径不写库 —— 修正配置应由管理端保存动作完成。
     */
    private int readExpire() {
        Optional<String> raw = configRepository.findValue(ConfigKeys.PAY_EXPIRE_MINUTES)
                .map(String::trim)
                .filter(s -> !s.isEmpty());
        if (raw.isEmpty()) {
            return DEFAULT_EXPIRE;
        }
        try {
            return Integer.parseInt(raw.get());
        } catch (NumberFormatException e) {
            log.warn("sys_config.{} 的值「{}」不是整数，回退默认 {} 分钟；请在管理端重新保存支付配置",
                    ConfigKeys.PAY_EXPIRE_MINUTES, raw.get(), DEFAULT_EXPIRE);
            return DEFAULT_EXPIRE;
        }
    }

    /** 写操作角色闸门：非 ADMIN 一律 403 */
    private void requireAdmin() {
        LoginUser user = LoginUserHolder.get();
        if (user == null) {
            throw new BusinessException(401, "未登录或登录已失效，请重新登录");
        }
        if (!ROLE_ADMIN.equals(user.getRole())) {
            throw new BusinessException(403, "无权限：仅管理员可修改支付配置");
        }
    }
}
