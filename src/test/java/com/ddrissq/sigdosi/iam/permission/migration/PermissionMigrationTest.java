package com.ddrissq.sigdosi.iam.permission.migration;

import com.ddrissq.sigdosi.iam.permission.model.PermissionCatalog;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionMigrationTest {

    @Test
    @DisplayName(value = "La migración conserva los datos existentes y solo completa al rol Admin")
    void givenExistingData_whenMigrate_thenKeepsDataAndCompletesAdminRole() {
        // Given
        DockerImageName image = DockerImageName.parse("postgis/postgis:18-3.6")
                .asCompatibleSubstituteFor("postgres");
        try (PostgreSQLContainer container = new PostgreSQLContainer(image)) {
            container.start();
            DataSource dataSource = new DriverManagerDataSource(
                    container.getJdbcUrl(), container.getUsername(), container.getPassword());
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            migrate(dataSource, "6");
            UUID admin = role(jdbc, "Admin");
            UUID other = role(jdbc, "Consulta");
            UUID custom = permission(jdbc, "CUSTOM", "READ");
            UUID existing = permission(jdbc, "USERS", "READ");
            assign(jdbc, admin, custom);
            assign(jdbc, other, existing);
            // When
            migrate(dataSource, "7");
            // Then
            assertThat(jdbc.queryForObject("SELECT id FROM role WHERE name = 'Admin'", UUID.class))
                    .isEqualTo(admin);
            assertThat(jdbc.queryForObject(
                    "SELECT id FROM permission WHERE module = 'USERS' AND action = 'READ'", UUID.class))
                    .isEqualTo(existing);
            assertThat(permissions(jdbc, other)).containsExactly("USERS_READ");
            assertThat(permissions(jdbc, admin))
                    .hasSize(PermissionCatalog.AUTHORITIES.size() + 1)
                    .containsAll(PermissionCatalog.AUTHORITIES)
                    .contains("CUSTOM_READ");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM role", Integer.class)).isEqualTo(2);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM permission", Integer.class))
                    .isEqualTo(PermissionCatalog.AUTHORITIES.size() + 1);
        }
    }

    private void migrate(DataSource dataSource, String target) {
        Flyway.configure()
                .dataSource(dataSource)
                .target(target)
                .load()
                .migrate();
    }

    private UUID role(JdbcTemplate jdbc, String name) {
        return jdbc.queryForObject(
                "INSERT INTO role (name, created_at, updated_at) VALUES (?, now(), now()) RETURNING id",
                UUID.class, name);
    }

    private UUID permission(JdbcTemplate jdbc, String module, String action) {
        return jdbc.queryForObject("""
                INSERT INTO permission (module, action, created_at, updated_at)
                VALUES (?, ?, now(), now()) RETURNING id
                """, UUID.class, module, action);
    }

    private void assign(JdbcTemplate jdbc, UUID role, UUID permission) {
        jdbc.update("INSERT INTO role_permission (role_id, permission_id) VALUES (?, ?)", role, permission);
    }

    private List<String> permissions(JdbcTemplate jdbc, UUID role) {
        return jdbc.queryForList("""
                SELECT p.module || '_' || p.action FROM role_permission rp
                JOIN permission p ON p.id = rp.permission_id
                WHERE rp.role_id = ?
                """, String.class, role);
    }

}
