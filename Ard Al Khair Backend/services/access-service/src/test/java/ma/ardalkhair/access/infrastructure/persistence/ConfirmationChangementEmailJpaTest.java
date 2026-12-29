package ma.ardalkhair.access.infrastructure.persistence;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.exceptions.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.exceptions.ReauthentificationRequise;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import ma.ardalkhair.access.entities.CompteEntity;
import ma.ardalkhair.access.repositories.ConfirmationChangementEmailJpa;
import ma.ardalkhair.access.repositories.CompteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfirmationChangementEmailJpaTest {
    private final IdentiteKeycloak identite = new IdentiteKeycloak("https://issuer.example.test", "fixture");
    private final UUID correlation = UUID.randomUUID();

    @Test
    void uneTraceDejaConfirmeeRenvoieLaVersionCourante() {
        var service = service((proxy, methode, arguments) -> switch (methode.getName()) {
            case "confirmOwnEmail" -> null;
            case "findByIssuerAndKeycloakId" -> Optional.of(entite(StatutCompte.ACTIF));
            case "emailConfirmationRecorded" -> {
                assertThat(arguments[1]).isEqualTo(correlation);
                yield true;
            }
            default -> throw new AssertionError(methode.getName());
        });
        assertThat(confirmer(service)).isEqualTo(12);
    }

    @Test
    void uneConfirmationNonEnregistreeEstUnConflit() {
        var service = service((proxy, methode, arguments) -> switch (methode.getName()) {
            case "confirmOwnEmail" -> null;
            case "findByIssuerAndKeycloakId" -> Optional.of(entite(StatutCompte.ACTIF));
            case "emailConfirmationRecorded" -> false;
            default -> throw new AssertionError(methode.getName());
        });
        assertThatThrownBy(() -> confirmer(service)).isInstanceOf(ConfirmationEmailEnConflit.class);
    }

    @Test
    void unConflitUniqueNeFuitPasLesDetailsDuPilote() {
        var service = service((proxy, methode, arguments) -> {
            throw new DataIntegrityViolationException("fixture", new SQLException("fixture", "23505"));
        });
        assertThatThrownBy(() -> confirmer(service)).isInstanceOf(ConfirmationEmailEnConflit.class).hasNoCause();
    }

    @Test
    void refuseUneConfirmationPourUnCompteBloque() {
        var service = service((proxy, methode, arguments) -> switch (methode.getName()) {
            case "confirmOwnEmail" -> null;
            case "findByIssuerAndKeycloakId" -> Optional.of(entite(StatutCompte.BLOQUE));
            default -> throw new AssertionError(methode.getName());
        });
        assertThatThrownBy(() -> confirmer(service)).isInstanceOf(AccesCompteRefuse.class);
    }

    @Test
    void authentificationTropAncienneRefuseAvantTouteRequete() {
        var service = service((proxy, methode, arguments) -> { throw new AssertionError(methode.getName()); });
        var now = Instant.now();
        assertThatThrownBy(() -> service.confirmer(identite, correlation, 11L, "verified@example.test",
                now, now.minusSeconds(301))).isInstanceOf(ReauthentificationRequise.class);
    }

    private long confirmer(ConfirmationChangementEmailJpa service) {
        var now = Instant.now();
        return service.confirmer(identite, correlation, 11L, "verified@example.test", now, now.minusSeconds(10));
    }

    private ConfirmationChangementEmailJpa service(InvocationHandler handler) {
        var repository = (CompteRepository) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {CompteRepository.class}, handler);
        return new ConfirmationChangementEmailJpa(repository);
    }

    private CompteEntity entite(StatutCompte statut) {
        var entity = new CompteEntity();
        var now = Instant.now();
        ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(entity, "issuer", identite.issuer());
        ReflectionTestUtils.setField(entity, "keycloakId", identite.subject());
        ReflectionTestUtils.setField(entity, "role", Role.AGRICULTEUR);
        ReflectionTestUtils.setField(entity, "statut", statut);
        ReflectionTestUtils.setField(entity, "createdAt", now);
        ReflectionTestUtils.setField(entity, "updatedAt", now);
        ReflectionTestUtils.setField(entity, "version", 12L);
        return entity;
    }
}
