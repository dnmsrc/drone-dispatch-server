package com.skyshow.dispatch.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 数据库连通性探针。
 *
 * <p>健康检查只关心「能不能执行一条最轻量查询」，不读任何业务表；但它仍是数据层职责，
 * 由本类持有 JDBC 调用，业务层（HealthService）不得直接持有 JdbcTemplate。
 */
@Repository
public class HealthRepository {

    private final JdbcTemplate jdbcTemplate;

    public HealthRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 执行 {@code SELECT 1}，库可用返回 true。 */
    public boolean ping() {
        Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        return one != null && one == 1;
    }
}