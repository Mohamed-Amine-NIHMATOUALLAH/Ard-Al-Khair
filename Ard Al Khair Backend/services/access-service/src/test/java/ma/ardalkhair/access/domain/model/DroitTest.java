package ma.ardalkhair.access.domain.model;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.Droit;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DroitTest {
    @Test
    void appliqueLeRoleCourantEtRefuseToutCompteInactif() {
        var id = new IdentiteKeycloak("https://issuer.example.test", "fixture");
        var now = Instant.parse("2026-11-29T12:00:00Z");
        var administrateur = new Compte(UUID.randomUUID(), id, Role.ADMINISTRATEUR, StatutCompte.ACTIF, now, now);
        var agriculteur = new Compte(UUID.randomUUID(), id, Role.AGRICULTEUR, StatutCompte.ACTIF, now, now);
        assertThat(Droit.ACCOUNT_LIST.autorisePour(administrateur)).isTrue();
        assertThat(Droit.ACCOUNT_LIST.autorisePour(agriculteur)).isFalse();
        assertThat(Droit.PROFILE_READ_SELF.autorisePour(agriculteur)).isTrue();
        assertThat(Droit.ACCOUNT_LIST.autorisePour(administrateur.changerStatut(StatutCompte.BLOQUE, now))).isFalse();
        assertThat(Droit.pour(Role.CONSEILLER_AGRICOLE)).containsExactly(
                Droit.PROFILE_READ_SELF, Droit.PROFILE_UPDATE_SELF, Droit.SESSION_READ_SELF, Droit.SESSION_REVOKE_SELF);
        assertThat(Droit.pour(Role.ADMINISTRATEUR)).containsExactly(Droit.values());
    }
}
