package ma.ardalkhair.access;

import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;

import ma.ardalkhair.access.application.port.in.ComptesPersonnels;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.Role;
import ma.ardalkhair.access.domain.model.StatutCompte;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.context.ApplicationContext;
import org.springframework.aop.support.AopUtils;
import ma.ardalkhair.access.application.port.in.AdministrationComptes;
import ma.ardalkhair.access.application.port.in.SessionsComptes;
import ma.ardalkhair.access.application.port.out.IdentitesKeycloak;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@ActiveProfiles("test")
@TestPropertySource(properties = "ACCESS_KEYCLOAK_CLIENT_SECRET=test-context-secret")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AccessApplicationIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    AdministrationComptes administrationComptes;

    @Autowired
    SessionsComptes sessions;

    @Autowired
    IdentitesKeycloak identitesKeycloak;

    @Test
    void buildsKeycloakEnabledAdministrativeAndSessionGraph() {
        assertThat(identitesKeycloak).isNotNull();
        assertThat(administrationComptes).isNotNull();
        assertThat(sessions).isNotNull();
        assertThat(applicationContext.getBean("reconciliationWorker")).isNotNull();
        assertThat(AopUtils.isAopProxy(administrationComptes)).isTrue();
        assertThat(applicationContext.getBean("administrationMutationController")).isNotNull();
        assertThat(applicationContext.getBean("sessionsController")).isNotNull();
    }

    @Autowired
    ComptesPersonnels comptes;

    @Test
    void persistsRegistrationAndPreservesExistingState() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "pg-fixture");
        var premier = comptes.inscrireAgriculteur(identite);
        var second = comptes.inscrireAgriculteur(identite);
        assertThat(second.id()).isEqualTo(premier.id());
        assertThat(second.role()).isEqualTo(Role.AGRICULTEUR);
        assertThat(second.statut()).isEqualTo(StatutCompte.EN_ATTENTE);
        assertThat(jdbc.queryForObject(
                "select count(*) from access_account where issuer = ? and keycloak_id = ?",
                Long.class, identite.issuer(), identite.subject())).isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                "select success from flyway_schema_history where version = '2'", Boolean.class)).isTrue();
    }

    @Test
    void migratesDatabase() {
        assertThat(jdbc.queryForObject(
                "select success from flyway_schema_history where version = '1'", Boolean.class))
                .isTrue();
    }

    @Test
    void reportsHealthAndRejectsAnonymousRequests() throws Exception {
        assertThat(get("/actuator/health")).isEqualTo(200);
        assertThat(get("/api/v1/accounts")).isEqualTo(401);
        assertThat(get("/actuator/prometheus")).isEqualTo(401);
    }

    @Test
    void activatesVerifiedFarmerOnlyOnceAndAuditsBothOperations() throws Exception {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "concurrent-activation");
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> comptes.inscrireAgriculteur(identite, true));
            var second = executor.submit(() -> comptes.inscrireAgriculteur(identite, true));
            assertThat(first.get().statut()).isEqualTo(StatutCompte.ACTIF);
            assertThat(second.get().id()).isEqualTo(first.get().id());
            assertThat(jdbc.queryForObject("select count(*) from access_account_audit where account_id = ?",
                    Long.class, first.get().id())).isEqualTo(2L);
        }
    }

    @Autowired
    ma.ardalkhair.access.application.port.in.ModificationProfilPersonnel profils;

    @Test
    void updatesOnlyAnActiveOwnProfileAndRejectsAStaleVersion() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "profile-owner");
        var actif = comptes.inscrireAgriculteur(identite, true);
        var modification = new ma.ardalkhair.access.domain.model.ProfilPersonnel("Nom", null, null);
        var modifie = profils.modifier(identite, modification, actif.version());
        assertThat(modifie.profil().nom()).isEqualTo("Nom");
        assertThat(modifie.version()).isEqualTo(actif.version() + 1);
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> profils.modifier(identite, modification, actif.version()))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.VersionProfilIncompatible.class);
    }

    @Autowired
    ma.ardalkhair.access.application.port.in.ConsultationAdministration consultationAdministration;

    @Autowired
    ma.ardalkhair.access.application.port.in.PreparationChangementEmail changementEmail;

    @Test
    void controleLaLectureAdministrativeAvecLeRoleCourantEtSesFiltres() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "admin-read");
        var acteur = comptes.inscrireAgriculteur(identite, true);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> consultationAdministration.roles(identite))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.AccesCompteRefuse.class);
        jdbc.update("update access_account set role = 'ADMINISTRATEUR', nom = 'Test%V1' where id = ?", acteur.id());
        assertThat(consultationAdministration.rechercher(identite, 0, 10, StatutCompte.ACTIF,
                Role.ADMINISTRATEUR, "%V1").comptes()).extracting(
                ma.ardalkhair.access.application.port.in.ConsultationAdministration.Ligne::id).containsExactly(acteur.id());
        assertThat(consultationAdministration.compte(identite, acteur.id()).role()).isEqualTo(Role.ADMINISTRATEUR);
        var reserve = comptes.inscrireAgriculteur(new IdentiteKeycloak(identite.issuer(), "reserve-admin"), true);
        jdbc.update("update access_account set role = 'ADMINISTRATEUR' where id = ?", reserve.id());
        jdbc.update("update access_account set statut = 'BLOQUE' where id = ?", acteur.id());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> consultationAdministration.compte(identite, acteur.id()))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.AccesCompteRefuse.class);
    }

    @Test
    void auditeLaPreparationEmailPourLeCompteActifEtUneAuthentificationRecente() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "email-change");
        var compte = comptes.inscrireAgriculteur(identite, true);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> changementEmail.preparer(identite, null, "old@example.test"))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.ReauthentificationRequise.class);
        changementEmail.preparer(identite, java.time.Instant.now().minusSeconds(1), "old@example.test");
        assertThat(jdbc.queryForObject("""
                select count(*) from access_account_audit
                where account_id = ? and action = 'REQUEST_EMAIL_CHANGE' and result = 'PREPARED'
                """, Long.class, compte.id())).isEqualTo(1L);
    }

    @Autowired
    ma.ardalkhair.access.application.port.in.ConfirmationChangementEmail confirmationEmail;

    @Test
    void confirmeLaNouvelleAdresseEtConserveUnAuditUnique() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "email-confirmation");
        var compte = comptes.inscrireAgriculteur(identite, true);
        var authentification = java.time.Instant.now().minusSeconds(5);
        var correlation = changementEmail.preparer(identite, authentification, "old@example.test");
        var emission = java.time.Instant.now().plusSeconds(1);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> confirmationEmail.confirmer(
                identite, correlation, compte.version(), "old@example.test", emission, authentification))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.ConfirmationEmailEnConflit.class);
        long version = confirmationEmail.confirmer(identite, correlation, compte.version(),
                "new@example.test", emission, authentification);
        assertThat(version).isEqualTo(compte.version() + 1);
        assertThat(confirmationEmail.confirmer(identite, correlation, compte.version(),
                "new@example.test", emission, authentification)).isEqualTo(version);
        assertThat(jdbc.queryForObject("""
                select count(*) from access_account_audit
                where account_id = ? and action = 'CONFIRM_EMAIL_CHANGE'
                """, Long.class, compte.id())).isEqualTo(1L);
    }

    @Test
    void uneSeuleConfirmationConcurrentePeutUtiliserLaVersionDuProfil() throws Exception {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "concurrent-email");
        var compte = comptes.inscrireAgriculteur(identite, true);
        var authentification = java.time.Instant.now().minusSeconds(5);
        var premiere = changementEmail.preparer(identite, authentification, "initial@example.test");
        var seconde = changementEmail.preparer(identite, authentification, "initial@example.test");
        var emission = java.time.Instant.now().plusSeconds(1);
        var depart = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var premier = executor.submit(() -> {
                depart.await();
                return tenterConfirmation(compte, premiere, "first@example.test", emission, authentification);
            });
            var second = executor.submit(() -> {
                depart.await();
                return tenterConfirmation(compte, seconde, "second@example.test", emission, authentification);
            });
            depart.countDown();
            assertThat(java.util.List.of(premier.get(10, java.util.concurrent.TimeUnit.SECONDS),
                    second.get(10, java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(true, false);
        }
        assertThat(jdbc.queryForObject("""
                select count(*) from access_account_audit
                where account_id = ? and action = 'CONFIRM_EMAIL_CHANGE'
                """, Long.class, compte.id())).isEqualTo(1L);
    }

    @Test
    void expireUneDemandeEmailApresTrenteMinutesEtRefuseSaConfirmation() {
        var identite = new IdentiteKeycloak("https://issuer.example.test", "expired-email-change");
        var compte = comptes.inscrireAgriculteur(identite, true);
        var authentification = java.time.Instant.now().minusSeconds(5);
        var correlation = changementEmail.preparer(identite, authentification, "initial@example.test");
        assertThat(jdbc.queryForObject("""
                select expires_at > now() and expires_at <= now() + interval '30 minutes' + interval '2 seconds'
                from access_email_change_intent where correlation_id = ?
                """, Boolean.class, correlation)).isTrue();
        jdbc.update("update access_email_change_intent set expires_at = now() - interval '1 second' where correlation_id = ?",
                correlation);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> confirmationEmail.confirmer(
                identite, correlation, compte.version(), "expired@example.test",
                java.time.Instant.now(), authentification))
                .isInstanceOf(ma.ardalkhair.access.application.port.in.ConfirmationEmailEnConflit.class);
    }

    private boolean tenterConfirmation(ma.ardalkhair.access.domain.model.Compte compte, java.util.UUID correlation,
                                        String email, java.time.Instant emission, java.time.Instant authentifieLe) {
        try {
            confirmationEmail.confirmer(compte.identite(), correlation, compte.version(), email, emission, authentifieLe);
            return true;
        } catch (ma.ardalkhair.access.application.port.in.ConfirmationEmailEnConflit exception) {
            return false;
        }
    }

    private int get(String path) throws Exception {
        var url = URI.create("http://127.0.0.1:" + port + path).toURL();
        var connection = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(10_000);
        try {
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }
}
