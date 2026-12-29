package ma.ardalkhair.access.presentation.controller;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.services.AdministrationComptes;
import ma.ardalkhair.access.restcontrollers.AdministrationMutationController;
import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.entities.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class AdministrationMutationControllerTest {
    private final IdentiteKeycloak admin = new IdentiteKeycloak("issuer", "admin");
    private final FakeAdministration fake = new FakeAdministration();
    private final AdministrationMutationController controller = new AdministrationMutationController(fake, "mfa");

    @Test void refusesMutationWithoutConfiguredMfa() {
        var jwt = Jwt.withTokenValue("token").header("alg", "none").subject("admin").issuer("issuer")
                .claim("azp", "ard-frontend").claim("acr", "other").build();
        assertThrows(AccesCompteRefuse.class, () -> controller.conseiller(jwt,
                new AdministrationMutationController.Demande("a@example.test", "n", "p")));
        assertFalse(fake.called);
    }

    @Test void createsAdvisorOnlyThroughInboundUseCase() {
        var jwt = Jwt.withTokenValue("token").header("alg", "none").subject("admin").issuer("issuer")
                .claim("azp", "ard-frontend").claim("acr", "mfa").build();
        var response = controller.conseiller(jwt, new AdministrationMutationController.Demande("a@example.test", "n", "p"));
        assertEquals(Role.CONSEILLER_AGRICOLE, response.role());
        assertTrue(fake.called);
    }

    private final class FakeAdministration implements AdministrationComptes {
        boolean called;
        public Compte creerConseiller(IdentiteKeycloak a, DemandeCreation d) { called = true; return compte(Role.CONSEILLER_AGRICOLE); }
        public Compte creerAdministrateur(IdentiteKeycloak a, DemandeCreation d) { return compte(Role.ADMINISTRATEUR); }
        public Compte transitionner(IdentiteKeycloak a, UUID id, StatutCompte s) { return compte(Role.AGRICULTEUR); }
        public Compte attribuerRole(IdentiteKeycloak a, UUID id, Role r) { return compte(r); }
        public Compte retirerRole(IdentiteKeycloak a, UUID id) { return compte(Role.AGRICULTEUR); }
        public void revoquerSessions(IdentiteKeycloak a, UUID id) { }
        private Compte compte(Role r) { return new Compte(UUID.randomUUID(), admin, r, StatutCompte.EN_ATTENTE, Instant.EPOCH, Instant.EPOCH); }
    }
}
