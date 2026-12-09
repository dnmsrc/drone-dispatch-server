package com.skyshow.dispatch.repository;

import com.skyshow.dispatch.common.BusinessException;
import com.skyshow.dispatch.entity.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * users 表数据访问：只写 SQL 与行映射，不含业务规则
 * （手机号脱敏、空值归一在 UserService 做）。
 *
 * <p>唯一例外：插入后拿不到自增主键属于写入完整性错误，直接抛 {@link BusinessException}(500)，
 * 避免调用方拿着 null 主键继续往下走，也让错误出口与全局异常处理保持一致。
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

    /* ═════════════════ H5 用户端鉴权 / 账号合并用到的单行读写 ═════════════════ */
    //
    // 与上面 findUserSummaries() 的只读聚合完全独立，互不影响。这里只提供「按身份位查一行」
    // 与「合并时改挂」所需的最小方法集，业务判断（是否合并、是否幂等）留在 H5AuthService。
    //
    // 口径：
    //   · 有效账号 = deleted = 0 且 merged_into IS NULL（影子账号不能再登录、不能再承载身份位）；
    //   · 身份位查询用 ORDER BY id ASC LIMIT 1：正常情况下唯一，脏数据（同 phone 多行）时
    //     取最早的那个账号，避免随机命中；
    //   · 带 ForUpdate 后缀的方法会加行锁（SELECT ... FOR UPDATE），只能在事务里调用，
    //     用来串行化「同一手机号/同一微信被两个请求同时绑」的竞争。

    /** users 行全字段（含 merged_into / merged_at，合并会话重指向要用）。 */
    private static final String USER_COLUMNS = "id, openid, nickname, avatar, phone, gender,"
            + " created_at, updated_at, deleted, deleted_at, merged_into, merged_at";

    private static final RowMapper<User> USER_MAPPER = (rs, rowNum) -> {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setOpenid(rs.getString("openid"));
        u.setNickname(rs.getString("nickname"));
        u.setAvatar(rs.getString("avatar"));
        u.setPhone(rs.getString("phone"));
        u.setGender(rs.getInt("gender"));
        u.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        u.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        u.setDeleted(rs.getInt("deleted"));
        u.setDeletedAt(rs.getObject("deleted_at", LocalDateTime.class));
        u.setMergedInto(rs.getObject("merged_into", Long.class));
        u.setMergedAt(rs.getObject("merged_at", LocalDateTime.class));
        return u;
    };

    /**
     * 按主键查一行，<b>不过滤</b> deleted / merged_into。
     *
     * <p>拦截器需要看到影子账号才能顺着 merged_into 把会话重指向主账号；过滤掉会把
     * 「合并后另一台设备的旧令牌」直接判成未登录（契约里明确要避免这种莫名踢人）。
     */
    public Optional<User> findById(Long id) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users WHERE id = ? LIMIT 1", USER_MAPPER, id);
        return list.stream().findFirst();
    }

    /** 按主键查一行并加行锁，必须在事务内调用（账号合并时锁住 source / target）。 */
    public Optional<User> findByIdForUpdate(Long id) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users WHERE id = ? LIMIT 1 FOR UPDATE",
                USER_MAPPER, id);
        return list.stream().findFirst();
    }

    /** 按主键查有效账号（deleted = 0 且非影子账号）。 */
    public Optional<User> findActiveById(Long id) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users"
                        + " WHERE id = ? AND deleted = 0 AND merged_into IS NULL LIMIT 1",
                USER_MAPPER, id);
        return list.stream().findFirst();
    }

    /** 按微信身份位查有效账号（微信登录用）。 */
    public Optional<User> findActiveByOpenid(String openid) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users"
                        + " WHERE openid = ? AND deleted = 0 AND merged_into IS NULL"
                        + " ORDER BY id ASC LIMIT 1",
                USER_MAPPER, openid);
        return list.stream().findFirst();
    }

    /** 按手机号身份位查有效账号（短信登录 / 绑手机号判重用好）。 */
    public Optional<User> findActiveByPhone(String phone) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users"
                        + " WHERE phone = ? AND deleted = 0 AND merged_into IS NULL"
                        + " ORDER BY id ASC LIMIT 1",
                USER_MAPPER, phone);
        return list.stream().findFirst();
    }

    /** 按手机号身份位查有效账号并加行锁，必须在事务内调用（绑手机号时锁住目标账号）。 */
    public Optional<User> findActiveByPhoneForUpdate(String phone) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users"
                        + " WHERE phone = ? AND deleted = 0 AND merged_into IS NULL"
                        + " ORDER BY id ASC LIMIT 1 FOR UPDATE",
                USER_MAPPER, phone);
        return list.stream().findFirst();
    }

    /** 按微信身份位查有效账号并加行锁，必须在事务内调用（绑微信时锁住目标账号）。 */
    public Optional<User> findActiveByOpenidForUpdate(String openid) {
        List<User> list = jdbcTemplate.query(
                "SELECT " + USER_COLUMNS + " FROM users"
                        + " WHERE openid = ? AND deleted = 0 AND merged_into IS NULL"
                        + " ORDER BY id ASC LIMIT 1 FOR UPDATE",
                USER_MAPPER, openid);
        return list.stream().findFirst();
    }

    /**
     * 新建一行用户，返回自增主键。
     *
     * <p>openid / phone 允许传 null（另一种身份位尚未绑定）。avatar 传 null 表示「还没拿到微信头像」，
     * 对应 H5 契约的 {@code profileReady=false}。
     */
    public long insert(String openid, String nickname, String avatar, String phone) {
        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO users (openid, nickname, avatar, phone, gender) VALUES (?, ?, ?, ?, 0)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, openid);
            ps.setString(2, nickname);
            ps.setString(3, avatar);
            ps.setString(4, phone);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            // 主键回填失败说明 INSERT 实际未落库；对外统一成 500 文案，不把内部细节回给客户端
            throw new BusinessException(500, "用户创建失败，请稍后重试");
        }
        return key.longValue();
    }

    /** 回填昵称 / 头像（微信 snsapi_userinfo 授权后调用）。 */
    public int updateNicknameAvatar(Long id, String nickname, String avatar) {
        return jdbcTemplate.update(
                "UPDATE users SET nickname = ?, avatar = ? WHERE id = ?", nickname, avatar, id);
    }

    /** 更新手机号身份位（传 null 表示解绑，合并时把 source 的身份位置空）。 */
    public int updatePhone(Long id, String phone) {
        return jdbcTemplate.update("UPDATE users SET phone = ? WHERE id = ?", phone, id);
    }

    /** 更新微信身份位（传 null 表示解绑，合并时把 source 的身份位置空）。 */
    public int updateOpenid(Long id, String openid) {
        return jdbcTemplate.update("UPDATE users SET openid = ? WHERE id = ?", openid, id);
    }

    /**
     * 把 source 标记成影子账号（merged_into + merged_at）。
     *
     * <p>不删行：订单审计要能追到「这单原本挂在这个 id 下」，另一端旧令牌也要能顺着
     * merged_into 重指向主账号。
     */
    public int markMerged(Long sourceId, Long targetId) {
        return jdbcTemplate.update(
                "UPDATE users SET merged_into = ?, merged_at = NOW(3) WHERE id = ?",
                targetId, sourceId);
    }

    /**
     * 合并时把 source 名下未删除的订单改挂到 target，返回订单数（前端据此提示「N 笔订单已转入」）。
     *
     * <p>{@code deleted = 0} 与契约一致：已软删订单不参与迁移，但仍留在原 user_id 上供审计。
     * 订单下的价格明细 / 事件 / 支付 / 退款都通过 order_id 关联，订单迁了自动跟着走。
     * <b>以后新增任何带 user_id 的表，必须同步加到这里（漏了就是丢数据）。</b>
     */
    public int moveOrders(Long sourceId, Long targetId) {
        return jdbcTemplate.update(
                "UPDATE orders SET user_id = ? WHERE user_id = ? AND deleted = 0",
                targetId, sourceId);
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