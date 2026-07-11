package com.ardkyer.borrowme;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class FlywayMigrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @Test
    @DisplayName("V1-V2 migration이 대여 생명주기 schema를 생성")
    void migrationsCreateLifecycleSchema() {
        JdbcTemplate jdbc = resetDatabase();
        migrate(jdbc, null);

        List<String> tables = jdbc.queryForList("SHOW TABLES", String.class);
        assertThat(tables).contains(
                "flyway_schema_history",
                "user",
                "products",
                "reservations",
                "reservation_transitions",
                "notification"
        );

        assertThat(columnNames(jdbc, "products")).contains("archived_at");
        assertThat(columnNames(jdbc, "notification"))
                .contains("reservation_id", "reservation_event_key");
        Integer applied = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1",
                Integer.class
        );
        assertThat(applied).isEqualTo(2);
    }

    @Test
    @DisplayName("V1 예약 상태를 V2 상태와 최초 transition으로 이관")
    void migratesExistingReservationStates() {
        JdbcTemplate jdbc = resetDatabase();
        migrate(jdbc, MigrationVersion.fromVersion("1"));

        jdbc.update("""
                INSERT INTO `user` (id, username, email, email_verified)
                VALUES (1, 'owner@test.com', 'owner@test.com', 1),
                       (2, 'borrower@test.com', 'borrower@test.com', 1)
                """);
        jdbc.update("""
                INSERT INTO products (
                    id, user_id, title, image_url, total_quantity, available_quantity,
                    reservation_status, created_at, updated_at
                ) VALUES (1, 1, '카메라', 'camera.jpg', 5, 2, 'RESERVED', NOW(6), NOW(6))
                """);
        jdbc.update("""
                INSERT INTO reservations (
                    id, product_id, user_id, quantity, status, created_at, updated_at
                ) VALUES
                    (1, 1, 2, 1, 'PENDING', NOW(6), NOW(6)),
                    (2, 1, 2, 1, 'CONFIRMED', NOW(6), NOW(6)),
                    (3, 1, 2, 1, 'COMPLETED', NOW(6), NOW(6))
                """);

        migrate(jdbc, null);

        assertThat(jdbc.queryForList(
                "SELECT status FROM reservations ORDER BY id", String.class
        )).containsExactly("REQUESTED", "APPROVED", "BORROWED");
        assertThat(jdbc.queryForList(
                "SELECT to_status FROM reservation_transitions ORDER BY reservation_id", String.class
        )).containsExactly("REQUESTED", "APPROVED", "BORROWED");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservation_transitions WHERE action = 'MIGRATED'", Integer.class
        )).isEqualTo(3);
    }

    private JdbcTemplate resetDatabase() {
        JdbcTemplate jdbc = jdbc(mysql.getJdbcUrl());
        DriverManagerDataSource dataSource = (DriverManagerDataSource) jdbc.getDataSource();
        Flyway.configure()
                .dataSource(dataSource)
                .cleanDisabled(false)
                .load()
                .clean();
        return jdbc;
    }

    private JdbcTemplate jdbc(String url) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        dataSource.setUrl(url);
        dataSource.setUsername(mysql.getUsername());
        dataSource.setPassword(mysql.getPassword());
        return new JdbcTemplate(dataSource);
    }

    private void migrate(JdbcTemplate jdbc, MigrationVersion target) {
        DriverManagerDataSource dataSource = (DriverManagerDataSource) jdbc.getDataSource();
        var configuration = Flyway.configure().dataSource(dataSource);
        if (target != null) {
            configuration.target(target);
        }
        configuration.load().migrate();
    }

    private List<String> columnNames(JdbcTemplate jdbc, String table) {
        return jdbc.queryForList(
                """
                SELECT COLUMN_NAME
                FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = ?
                """,
                String.class,
                table
        );
    }
}
