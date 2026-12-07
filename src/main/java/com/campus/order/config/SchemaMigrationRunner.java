package com.campus.order.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;

/**
 * 旧库平滑升级：Hibernate 的 ddl-auto=update 在非空表上添加“NOT NULL 布尔列”时会失败，
 * 导致 gender_verified / risk_flag / risk_handled 三列缺失。这里在应用启动前显式补齐，
 * 不影响已有数据，也兼容 MySQL 与 H2。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public SchemaMigrationRunner(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        addBooleanColumn("t_user", "gender_verified");
        addBooleanColumn("t_user", "super_admin");
        addBooleanColumn("t_chat_message", "risk_flag");
        addBooleanColumn("t_chat_message", "risk_handled");
    }

    private void addBooleanColumn(String table, String column) {
        try {
            if (columnExists(table, column)) {
                return;
            }
            String sql = "alter table " + table + " add column " + column + " boolean not null default false";
            jdbcTemplate.execute(sql);
            log.info("旧库升级：已为 {} 添加列 {}", table, column);
        } catch (Exception e) {
            log.error("旧库升级失败：{}.{} — {}", table, column, e.getMessage());
        }
    }

    private boolean columnExists(String table, String column) throws Exception {
        try (Connection connection = dataSource.getConnection();
             ResultSet rs = connection.getMetaData().getColumns(null, null, null, null)) {
            while (rs.next()) {
                if (table.equalsIgnoreCase(rs.getString("TABLE_NAME"))
                        && column.equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }
}
