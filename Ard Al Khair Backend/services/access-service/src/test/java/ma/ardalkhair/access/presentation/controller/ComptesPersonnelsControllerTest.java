package ma.ardalkhair.access.presentation.controller;

import java.nio.charset.StandardCharsets;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.ComptesPersonnels;
import ma.ardalkhair.access.restcontrollers.ComptesPersonnelsController;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComptesPersonnelsControllerTest {
    private final ComptesPersonnelsController controleur = new ComptesPersonnelsController(new ComptesPersonnels() {
        @Override
        public Compte inscrireAgriculteur(IdentiteKeycloak identite) {
            throw new AssertionError("Une requête rejetée ne doit pas atteindre le service");
        }

        @Override
        public Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean emailVerifie) {
            throw new AssertionError("Une requête rejetée ne doit pas atteindre le service");
        }

        @Override
        public Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean emailVerifie, ProfilPersonnel profil) {
            throw new AssertionError("Une requête rejetée ne doit pas atteindre le service");
        }

        @Override
        public Compte consulterStatut(IdentiteKeycloak identite) {
            throw new AssertionError("Une requête rejetée ne doit pas atteindre le service");
        }

        @Override
        public Compte consulterProfilActif(IdentiteKeycloak identite) {
            throw new AssertionError("Une requête rejetée ne doit pas atteindre le service");
        }
    }, (jeton, sujet, email) -> {
        throw new AssertionError("Une requête rejetée ne doit pas joindre Keycloak");
    }, true);

    @Test
    void refuseUneDemandeDeRoleAvecInscription() {
        var requete = new MockHttpServletRequest();
        requete.setContent("""
                {"role":"ADMINISTRATEUR"}
                """.getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> controleur.inscrireAgriculteur(jwt("ard-frontend"), requete))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erreur -> assertThat(erreur.getStatusCode())
                                .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void refuseLeCompteDeServiceDansUneApiPersonnelle() {
        assertThatThrownBy(() -> controleur.profil(jwt("ard-access-service")))
                .isInstanceOf(AccesCompteRefuse.class);
    }

    private Jwt jwt(String client) {
        return Jwt.withTokenValue("fixture").header("alg", "RS256")
                .issuer("https://identity.example.test").subject("fixture-subject")
                .claim("azp", client).build();
    }
}
