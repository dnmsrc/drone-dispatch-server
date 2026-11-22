package com.skyshow.dispatch.repository;

import com.skyshow.dispatch.entity.ApplyDraft;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** apply_draft 数据访问：只写 SQL 与行映射，不含草稿业务规则。 */
@Repository
public class ApplyDraftRepository {

    private static final RowMapper<ApplyDraft> MAPPER = (rs, rowNum) -> {
        ApplyDraft draft = new ApplyDraft();
        draft.setId(rs.getLong("id"));
        draft.setUserId(rs.getLong("user_id"));
        draft.setPayload(rs.getString("payload"));
        draft.setCreatedAt(rs.getObject("created_at", java.time.LocalDateTime.class));
        draft.setUpdatedAt(rs.getObject("updated_at", java.time.LocalDateTime.class));
        return draft;
    };

    private static final String COLUMNS = "id, user_id, payload, created_at, updated_at";

    private final JdbcTemplate jdbcTemplate;

    public ApplyDraftRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 查该用户的草稿，没有返回 empty（= 该用户还没有草稿，属正常状态） */
    public Optional<ApplyDraft> findByUserId(Long userId) {
        String sql = "SELECT " + COLUMNS + " FROM apply_draft WHERE user_id = ? LIMIT 1";
        List<ApplyDraft> list = jdbcTemplate.query(sql, MAPPER, userId);
        return list.stream().findFirst();
    }

    /**
     * 按 user_id upsert 整份草稿（覆盖式，靠 uk_apply_draft_user 命中）。
     *
     * <p>用 upsert 而不是「先查再插/改」：H5 是 800ms 节流后高频 PUT，先查再写会留下
     * 两个请求都查不到、都去 INSERT 的并发窗口 —— 那时唯一键会让其中一个报 1062，
     * 表现为前端偶发「保存失败」。单条 upsert 天然原子，唯一键只用来兜底防双行。
     *
     * <p>{@code updated_at} 由列的 ON UPDATE CURRENT_TIMESTAMP(3) 维护，这里不显式赋值；
     * payload 与旧值完全相同时 MySQL 认为行未变更、不会刷新 updated_at（对 H5 无影响，
     * 该字段不参与前端逻辑）。
     */
    public int upsert(Long userId, String payload) {
        String sql = "INSERT INTO apply_draft (user_id, payload) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE payload = VALUES(payload)";
        return jdbcTemplate.update(sql, userId, payload);
    }

    /** 删除该用户的草稿（幂等：没有行时返回 0，不报错） */
    public int deleteByUserId(Long userId) {
        return jdbcTemplate.update("DELETE FROM apply_draft WHERE user_id = ?", userId);
    }
}