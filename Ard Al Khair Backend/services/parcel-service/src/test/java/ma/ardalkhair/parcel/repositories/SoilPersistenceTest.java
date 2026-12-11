package ma.ardalkhair.parcel.repositories;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validation Flyway et contraintes PostgreSQL de soil_analysis.
 * Test d'intégration restauré depuis l'ancien SoilPersistenceTest.
 */
class SoilPersistenceTest {

    @Test
    void migratesAndRetainsTwoRevisions() throws Exception {
        try (var pg = new PostgreSQLContainer("postgres:17.12")) {
            pg.start();
            var flyway = Flyway.configure()
                    .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
                    .load();
            assertEquals(1, flyway.migrate().migrationsExecuted);
            assertEquals(0, flyway.migrate().migrationsExecuted); // idempotent

            String id = "6f42fcdb-fedd-43fa-8a4c-0fe391bfe193";
            String insert = "INSERT INTO soil_analysis(plot_id,revision,texture,drainage,origin,ph) VALUES ('" + id + "',";

            try (var c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
                 var st = c.createStatement()) {
                st.executeUpdate("INSERT INTO agricultural_plot VALUES ('" + id + "',gen_random_uuid(),'P-02',20)");
                st.executeUpdate(insert + "1,'UNKNOWN','UNKNOWN','USER',NULL)");
                st.executeUpdate(insert + "2,'LOAM','GOOD','LAB',7.4)");
                // Violation PK : doublon (plot_id, revision)
                assertThrows(SQLException.class, () -> st.executeUpdate(insert + "2,'LOAM','GOOD','LAB',6.5)"));
                // Violation CHECK : ph > 14
                assertThrows(SQLException.class, () -> st.executeUpdate(insert + "3,'LOAM','GOOD','LAB',15)"));
            }

            try (var c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
                 var st = c.createStatement();
                 var rs = st.executeQuery("SELECT ph,origin FROM soil_analysis ORDER BY revision")) {
                assertTrue(rs.next());
                assertNull(rs.getObject(1));
                assertEquals("USER", rs.getString(2));
                assertTrue(rs.next());
                assertEquals("7.4", rs.getString(1));
                assertEquals("LAB", rs.getString(2));
                assertFalse(rs.next());
            }
        }
    }
}
