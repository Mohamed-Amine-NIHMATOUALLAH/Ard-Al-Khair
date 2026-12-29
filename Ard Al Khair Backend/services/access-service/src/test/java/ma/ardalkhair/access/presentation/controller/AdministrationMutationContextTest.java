package ma.ardalkhair.access.presentation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import ma.ardalkhair.access.services.AdministrationComptes;
import ma.ardalkhair.access.restcontrollers.AdministrationMutationController;
import ma.ardalkhair.access.entities.*;
import java.util.UUID;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.support.GenericApplicationContext;

class AdministrationMutationContextTest {
    @Test void resolvesInboundAdministrationPortAndController() {
        try (var context = new GenericApplicationContext()) {
            var administration = new FakeAdministration();
            context.registerBean(AdministrationComptes.class, () -> administration);
            context.registerBean(AdministrationMutationController.class, () -> new AdministrationMutationController(administration, "ard-admin-mfa"));
            context.refresh();
            assertThat(context.getBean(AdministrationComptes.class)).isSameAs(administration);
            assertThat(context.getBean(AdministrationMutationController.class)).isNotNull();
        }
    }

    private static final class FakeAdministration implements AdministrationComptes {
        public Compte creerConseiller(IdentiteKeycloak a, DemandeCreation d){return null;}
        public Compte creerAdministrateur(IdentiteKeycloak a, DemandeCreation d){return null;}
        public Compte transitionner(IdentiteKeycloak a, UUID id, StatutCompte s){return null;}
        public Compte attribuerRole(IdentiteKeycloak a, UUID id, Role r){return null;}
        public Compte retirerRole(IdentiteKeycloak a, UUID id){return null;}
        public void revoquerSessions(IdentiteKeycloak a, UUID id){}
    }
}
