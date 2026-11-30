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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class BootstrapFirstAdministratorIT {
    private static final String ISSUER = "https://issuer.example.test";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");

    @Test
    void onlyOneCandidateCanBecomeTheFirstAdministrator() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .load().migrate();
        insertCandidate("pending", "EN_ATTENTE");
        assertThatThrownBy(() -> bootstrap("pending")).isInstanceOfSatisfying(SQLException.class, error ->
                assertThat(error.getMessage()).contains("BOOTSTRAP_CANDIDATE_NOT_ACTIVE"));

        insertCandidate("first", "ACTIF");
        insertCandidate("second", "ACTIF");
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt("first", ready, start));
            var second = pool.submit(() -> attempt("second", ready, start));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var outcomes = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertThat(outcomes).contains("refused");
            String winner = outcomes.stream().filter(result -> !result.equals("refused")).findFirst().orElseThrow();
            assertThat(bootstrap(winner)).isEqualTo("ALREADY_INITIALIZED");
        }
        try (var connection = connect(); var statement = connection.createStatement();
             var rows = statement.executeQuery("""
                     select count(*) from access_account_audit
                     where action = 'BOOTSTRAP_FIRST_ADMINISTRATOR' and result = 'SUCCESS'
                     """)) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getInt(1)).isEqualTo(1);
        }
    }

    private String attempt(String candidate, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Le test concurrent n'a pas démarré.");
        }
        try {
            assertThat(bootstrap(candidate)).isEqualTo("INITIALIZED");
            return candidate;
        } catch (SQLException error) {
            if ("23514".equals(error.getSQLState()) && error.getMessage().contains("BOOTSTRAP_ALREADY_USED")) {
                return "refused";
            }
            throw error;
        }
    }

    private void insertCandidate(String subject, String status) throws SQLException {
        try (var connection = connect(); var statement = connection.prepareStatement("""
                insert into access_account (id, issuer, keycloak_id, role, statut, created_at, updated_at, version)
                values (?, ?, ?, 'AGRICULTEUR', ?, now(), now(), 0)
                """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setString(2, ISSUER);
            statement.setString(3, subject);
            statement.setString(4, status);
            statement.executeUpdate();
        }
    }

    private String bootstrap(String subject) throws SQLException {
        try (var connection = connect();
             var statement = connection.prepareStatement("select bootstrap_first_administrator(?, ?, ?)")) {
            statement.setQueryTimeout(8);
            statement.setString(1, ISSUER);
            statement.setString(2, subject);
            statement.setObject(3, UUID.randomUUID());
            try (var rows = statement.executeQuery()) {
                assertThat(rows.next()).isTrue();
                return rows.getString(1);
            }
        }
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
