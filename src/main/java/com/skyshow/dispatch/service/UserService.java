package com.skyshow.dispatch.service;

import com.skyshow.dispatch.dto.user.UserListItemVO;
import com.skyshow.dispatch.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户管理业务服务（对应管理端 web 用户管理页 user/list）。
 *
 * <p>当前只有列表查询：数据访问层给出「用户 + 订单聚合」原始行，
 * 本类负责两件业务规则，保证接口契约稳定：
 * <ol>
 *   <li>手机号脱敏：列表只回前 3 位 + **** + 后 4 位，完整号码不出接口；</li>
 *   <li>空值归一：avatar 为空时给空串（前端按昵称首字符占位，不依赖 null 判断）。</li>
 * </ol>
 */
@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** 用户列表：基础档案 + 订单聚合，按累计消费降序（数据访问层已排好序） */
    public List<UserListItemVO> listUsers() {
        return userRepository.findUserSummaries().stream()
                .map(row -> new UserListItemVO(
                        row.id(),
                        row.nickname(),
                        maskPhone(row.phone()),
                        row.gender(),
                        row.avatar() == null ? "" : row.avatar(),
                        row.createdAt(),
                        row.orderCount(),
                        row.totalSpent(),
                        row.lastOrderAt()))
                .toList();
    }

    /**
     * 手机号脱敏：保留前 3 位与后 4 位，中间固定 4 个星号（138****6601），
     * 与原型 mock-server 的列表口径一致。
     *
     * <p>正常手机号为 11 位；不足 7 位的异常数据（测试 / 脏数据）整串打码，
     * 不让短号因「前 3 后 4」全部露出。null / 空白统一返回空串。
     *
     * <p>包内可见（非 public）：脱敏是 Service 内部规则，不对外复用，
     * 避免别处误用成「加密」。
     */
    static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return "";
        }
        String p = phone.trim();
        if (p.length() >= 7) {
            return p.substring(0, 3) + "****" + p.substring(p.length() - 4);
        }
        return "*".repeat(p.length());
    }
}