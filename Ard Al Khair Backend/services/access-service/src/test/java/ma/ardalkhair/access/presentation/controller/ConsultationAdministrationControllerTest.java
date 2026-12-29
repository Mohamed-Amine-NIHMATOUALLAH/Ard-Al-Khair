package ma.ardalkhair.access.presentation.controller;

import java.util.List;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.ConsultationAdministration;
import ma.ardalkhair.access.restcontrollers.ConsultationAdministrationController;
import ma.ardalkhair.access.entities.Droit;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsultationAdministrationControllerTest {
    private final ConsultationAdministrationController controller = new ConsultationAdministrationController(
            new ConsultationAdministration() {
                @Override
                public Page rechercher(IdentiteKeycloak identite, int page, int taille, StatutCompte statut,
                                       Role role, String recherche) {
                    throw new AssertionError("Unexpected account search");
                }

                @Override
                public Ligne compte(IdentiteKeycloak identite, UUID id) {
                    throw new AssertionError("Unexpected account read");
                }

                @Override
                public List<RoleAvecDroits> roles(IdentiteKeycloak identite) {
                    assertThat(identite.subject()).isEqualTo("fixture-admin");
                    return List.of(new RoleAvecDroits(Role.ADMINISTRATEUR, List.of(Droit.ROLE_READ)));
                }

                @Override
                public List<Droit> droits(IdentiteKeycloak identite) {
                    throw new AssertionError("Unexpected permission read");
                }
            }, "ard-admin-mfa");

    @Test
    void refuseUnJetonSansLeNiveauMfaDedie() {
        assertThatThrownBy(() -> controller.roles(jwt("1"))).isInstanceOf(AccesCompteRefuse.class);
    }

    @Test
    void laisseLaDecisionMetierAuPortApresLeMfa() {
        assertThat(controller.roles(jwt("ard-admin-mfa"))).containsExactly(
                new ConsultationAdministration.RoleAvecDroits(Role.ADMINISTRATEUR, List.of(Droit.ROLE_READ)));
    }

    private Jwt jwt(String acr) {
        return Jwt.withTokenValue("fixture").header("alg", "RS256")
                .issuer("https://issuer.example.test").subject("fixture-admin")
                .claim("azp", "ard-frontend").claim("acr", acr).build();
    }
}
