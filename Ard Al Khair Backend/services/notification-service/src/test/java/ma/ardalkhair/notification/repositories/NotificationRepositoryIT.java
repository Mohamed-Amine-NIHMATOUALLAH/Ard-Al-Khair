package ma.ardalkhair.notification.repositories;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.*;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * Tests d'intégration PostgreSQL réels (Flyway, JPA).
 * RabbitMQ remplacé par un ConnectionFactory mock pour isoler le test de persistence.
 */
@Testcontainers
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:9090/realms/ard-al-khair",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs",
        "spring.security.oauth2.resourceserver.jwt.audiences=ard-notification-service",
        "NOTIFICATION_DB_PASSWORD=test",
        "spring.rabbitmq.host=localhost",
        "spring.rabbitmq.port=5672",
        "notification.rappel.polling-ms=3600000"  // désactive le scheduler en test
})
class NotificationRepositoryIT {

    @TestConfiguration
    static class RabbitMockConfig {
        /** Remplace la ConnectionFactory auto-configurée par un mock pour ce test. */
        @Bean
        @Primary
        org.springframework.amqp.rabbit.connection.ConnectionFactory connectionFactory() {
            // ConnectionFactory qui ne tente pas de se connecter
            var factory = new CachingConnectionFactory("localhost", 5672);
            return factory;
        }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17.12");

    @Autowired
    NotificationRepository repo;

    @Autowired
    ma.ardalkhair.notification.services.NotificationService notifService;

    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    private NotificationEntity creer(UUID dest) {
        return repo.save(NotificationEntity.creer(dest, TypeNotification.DIAGNOSTIC,
                Priorite.INFO, "k.t", "k.m", null,
                UUID.randomUUID(), "disease-service", null, T0));
    }

    @Test
    void sauvegarder_et_retrouver() {
        var dest = UUID.randomUUID();
        var saved = creer(dest);
        assertThat(repo.findById(saved.getId())).isPresent()
                .get().satisfies(n -> assertThat(n.getDestinataire()).isEqualTo(dest));
    }

    @Test
    void compter_non_lues() {
        var dest = UUID.randomUUID();
        creer(dest); creer(dest);
        assertThat(repo.countNonLuesByDest(dest)).isEqualTo(2);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    void marquer_toutes_lues() {
        var dest = UUID.randomUUID();
        creer(dest); creer(dest);
        // Utiliser le service pour bénéficier du @Transactional du service
        int updated = notifService.marquerToutesLues(dest);
        assertThat(updated).isEqualTo(2);
        assertThat(repo.countNonLuesByDest(dest)).isEqualTo(0);
    }

    @Test
    void deduplication_par_source_et_dest() {
        var dest = UUID.randomUUID();
        var src = UUID.randomUUID();
        repo.save(NotificationEntity.creer(dest, TypeNotification.CAPTEUR, Priorite.INFO,
                "k", "k", null, src, "sensor-service", null, T0));
        assertThat(repo.existsBySourceEvenementIdAndDestinataire(src, dest)).isTrue();
        assertThat(repo.existsBySourceEvenementIdAndDestinataire(src, UUID.randomUUID())).isFalse();
    }

    @Test
    void filtrer_par_type() {
        var dest = UUID.randomUUID();
        creer(dest);
        var page = repo.findByFiltre(dest, TypeNotification.DIAGNOSTIC, null, null,
                PageRequest.of(0, 10));
        assertThat(page.getContent()).hasSize(1);
        var empty = repo.findByFiltre(dest, TypeNotification.IRRIGATION, null, null,
                PageRequest.of(0, 10));
        assertThat(empty.getContent()).isEmpty();
    }

    @Test
    void marquer_lue_persist_date_lecture() {
        var dest = UUID.randomUUID();
        var saved = creer(dest);
        saved.marquerCommeLue(T0.plusSeconds(60));
        repo.save(saved);
        var updated = repo.findById(saved.getId()).orElseThrow();
        assertThat(updated.getStatut()).isEqualTo(StatutNotification.LUE);
        assertThat(updated.getDateLecture()).isNotNull();
    }
}
