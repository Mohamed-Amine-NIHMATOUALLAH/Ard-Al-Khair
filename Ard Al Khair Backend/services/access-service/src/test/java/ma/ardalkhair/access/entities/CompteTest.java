package ma.ardalkhair.access.entities;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompteTest {
    private final Instant maintenant = Instant.parse("2026-11-29T10:00:00Z");
    private final Compte compte = Compte.inscriptionAgriculteur(UUID.randomUUID(),
            new IdentiteKeycloak("https://identity.example.test", "subject"), maintenant);

    @Test
    void inscriptionEstNonPrivilegieeEtEnAttente() {
        assertThat(compte.role()).isEqualTo(Role.AGRICULTEUR);
        assertThat(compte.statut()).isEqualTo(StatutCompte.EN_ATTENTE);
        assertThat(compte.estActif()).isFalse();
    }

    @Test
    void cycleConserveIdentiteRoleEtDateDeCreation() {
        var actif = compte.changerStatut(StatutCompte.ACTIF, maintenant.plusSeconds(1));
        var bloque = actif.changerStatut(StatutCompte.BLOQUE, maintenant.plusSeconds(2));
        var debloque = bloque.changerStatut(StatutCompte.ACTIF, maintenant.plusSeconds(3));
        var desactive = debloque.changerStatut(StatutCompte.DESACTIVE, maintenant.plusSeconds(4));
        assertThat(actif.estActif()).isTrue();
        assertThat(bloque.estActif()).isFalse();
        assertThat(desactive.estActif()).isFalse();
        assertThat(desactive.id()).isEqualTo(compte.id());
        assertThat(desactive.identite()).isEqualTo(compte.identite());
        assertThat(desactive.role()).isEqualTo(compte.role());
        assertThat(desactive.creeLe()).isEqualTo(maintenant);
        assertThat(desactive.modifieLe()).isEqualTo(maintenant.plusSeconds(4));
        var reactive = desactive.changerStatut(StatutCompte.ACTIF, maintenant.plusSeconds(5));
        assertThat(reactive.estActif()).isTrue();
        assertThat(reactive.version()).isEqualTo(desactive.version());
    }

    @ParameterizedTest
    @EnumSource(value = StatutCompte.class, names = {"ACTIF"}, mode = EnumSource.Mode.EXCLUDE)
    void interditAutresTransitionsDepuisAttente(StatutCompte cible) {
        assertThatThrownBy(() -> compte.changerStatut(cible, maintenant))
                .isInstanceOf(TransitionCompteInvalide.class);
    }

    @Test
    void exigeUnSujetEtUnEmetteur() {
        assertThatThrownBy(() -> new IdentiteKeycloak("https://identity.example.test", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdentiteKeycloak(null, "subject"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refuseUneDateRegressive() {
        var actif = compte.changerStatut(StatutCompte.ACTIF, maintenant.plusSeconds(1));
        assertThatThrownBy(() -> actif.changerStatut(StatutCompte.BLOQUE, maintenant))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
