package com.skyshow.dispatch.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * users 表数据访问：只写 SQL 与行映射，不含业务规则
 * （手机号脱敏、空值归一在 UserService 做）。
 */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 列表聚合查询：一次 LEFT JOIN 出「用户 + 订单聚合」，避免逐用户再查（N+1）。
     *
     * <p>口径说明（与原型 mock-server GET /api/admin/users 一致）：
     * <ul>
     *   <li>左连接条件带 {@code o.deleted = 0}：已软删的订单不计入任何聚合；</li>
     *   <li>{@code order_count = COUNT(o.id)}：含已取消 / 已退款（原型同样按全部订单计数）；</li>
     *   <li>{@code total_spent}：只累加「已支付（paid_at 非空）且状态不是已取消 / 已退款」的金额，
     *       无订单或全被排除时为 0（COALESCE 兜底，避免 SUM 返回 NULL）；</li>
     *   <li>{@code last_order_at = MAX(o.created_at)}：无订单为 NULL；</li>
     *   <li>软删用户（u.deleted = 1）不出现在列表；</li>
     *   <li>默认按累计消费降序（页面的默认排序），同额按 id 升序保证结果稳定。</li>
     * </ul>
     *
     * <p>GROUP BY 列与 SELECT 的非聚合列一一对应，满足 MySQL 8 ONLY_FULL_GROUP_BY。
     * 聚合走 idx_orders_user（user_id），用户表按主键扫描，量级在演示与小规模运营下足够。
     */
    private static final String LIST_SQL = "SELECT u.id, u.nickname, u.phone, u.gender, u.avatar,"
            + " u.created_at,"
            + " COUNT(o.id) AS order_count,"
            + " COALESCE(SUM(CASE WHEN o.paid_at IS NOT NULL"
            + " AND o.status NOT IN ('CANCELLED', 'REFUNDED')"
            + " THEN o.total_amount ELSE 0 END), 0) AS total_spent,"
            + " MAX(o.created_at) AS last_order_at"
            + " FROM users u"
            + " LEFT JOIN orders o ON o.user_id = u.id AND o.deleted = 0"
            + " WHERE u.deleted = 0"
            + " GROUP BY u.id, u.nickname, u.phone, u.gender, u.avatar, u.created_at"
            + " ORDER BY total_spent DESC, u.id ASC";

    /** 一行查询结果 → 一个聚合行对象；phone 此处仍是明文，脱敏交给 Service */
    private static final RowMapper<UserSummary> MAPPER = (rs, rowNum) -> new UserSummary(
            rs.getLong("id"),
            rs.getString("nickname"),
            rs.getString("phone"),
            rs.getInt("gender"),
            rs.getString("avatar"),
            rs.getObject("created_at", LocalDateTime.class),
            rs.getLong("order_count"),
            rs.getBigDecimal("total_spent"),
            rs.getObject("last_order_at", LocalDateTime.class));

    /** 查询全部未删除用户的列表聚合行（按累计消费降序） */
    public List<UserSummary> findUserSummaries() {
        return jdbcTemplate.query(LIST_SQL, MAPPER);
    }

    /**
     * 聚合结果行（数据访问层内部结构）：用户基础档案 + 订单聚合。
     * phone 为库内明文，只有 Service 转 VO 时才会脱敏，避免误把明文直接串给接口。
     */
    public record UserSummary(
            Long id,
            String nickname,
            String phone,
            Integer gender,
            String avatar,
            LocalDateTime createdAt,
            long orderCount,
            BigDecimal totalSpent,
            LocalDateTime lastOrderAt) {
    }
}