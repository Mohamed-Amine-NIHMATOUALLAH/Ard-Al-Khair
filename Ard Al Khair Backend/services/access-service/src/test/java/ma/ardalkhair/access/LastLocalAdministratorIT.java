package ma.ardalkhair.access;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class LastLocalAdministratorIT {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");

    @Test
    void concurrentChangesCannotRemoveBothActiveAdministrators() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load().migrate();

        UUID first = insertAdministrator();
        UUID second = insertAdministrator();
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var block = pool.submit(() -> removeRoleOrBlock(first,
                    "update access_account set statut = 'BLOQUE' where id = ?", ready, start));
            var remove = pool.submit(() -> removeRoleOrBlock(second,
                    "update access_account set role = 'AGRICULTEUR' where id = ?", ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(List.of(block.get(10, TimeUnit.SECONDS), remove.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder("committed", "protected");
        }
        try (var connection = connect();
             var query = connection.prepareStatement(
                     "select count(*) from access_account where role = 'ADMINISTRATEUR' and statut = 'ACTIF'");
             var rows = query.executeQuery()) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
    }

    private UUID insertAdministrator() throws SQLException {
        UUID id = UUID.randomUUID();
        try (var connection = connect(); var insert = connection.prepareStatement("""
                insert into access_account (id, issuer, keycloak_id, role, statut, created_at, updated_at, version)
                values (?, 'http://issuer.example.test', ?, 'ADMINISTRATEUR', 'ACTIF', now(), now(), 0)
                """)) {
            insert.setObject(1, id);
            insert.setString(2, id.toString());
            insert.executeUpdate();
        }
        return id;
    }

    private String removeRoleOrBlock(UUID id, String sql, CountDownLatch ready, CountDownLatch start)
            throws Exception {
        try (var connection = connect(); var update = connection.prepareStatement(sql)) {
            update.setQueryTimeout(8);
            update.setObject(1, id);
            ready.countDown();
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Le test concurrent n'a pas démarré.");
            }
            update.executeUpdate();
            return "committed";
        } catch (SQLException exception) {
            if ("23514".equals(exception.getSQLState())
                    && exception.getMessage().contains("LAST_ACTIVE_ADMIN_PROTECTED")) {
                return "protected";
            }
            throw exception;
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
