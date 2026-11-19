package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.user.UserListItemVO;
import com.skyshow.dispatch.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户管理接口（管理端）：对应 web「用户管理」页（user/list）。
 *
 * <p>路径不加 /admin 前缀，与 venue/dict/pricing 风格保持一致；
 * 权限靠登录角色而非 URL 前缀区分，本接口登录即可读（写接口待后续补）。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * 用户列表（users + 订单聚合，按累计消费降序）。
     *
     * <p>页面没有搜索区与分页（与原型一致：一次加载全量），
     * 因此不接收查询参数；用户量上来后再补 page/size 与筛选条件。
     * 未登录由 JwtAuthInterceptor 统一返回 401。
     */
    @GetMapping
    public Result<List<UserListItemVO>> list() {
        return Result.success(userService.listUsers());
    }
}