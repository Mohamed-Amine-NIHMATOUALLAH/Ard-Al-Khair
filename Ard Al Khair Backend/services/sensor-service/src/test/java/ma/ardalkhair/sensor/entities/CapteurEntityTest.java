package ma.ardalkhair.sensor.entities;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests des invariants de CapteurEntity.
 * Remplace l'ancien CapteurTest (record Capteur supprimé lors de la migration layered).
 */
class CapteurEntityTest {

    private static final Instant T0 = Instant.parse("2026-12-10T10:00:00Z");

    @Test
    void refuseLesDonneesIncompletes() {
        // parcelleId null → IllegalArgumentException
        assertThatThrownBy(() -> CapteurEntity.creer(UUID.randomUUID(), "user", null,
                "Sol", "HUMIDITE", "%", T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refuseNomVide() {
        assertThatThrownBy(() -> CapteurEntity.creer(UUID.randomUUID(), "user",
                UUID.randomUUID(), "", "HUMIDITE", "%", T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void creeUnCapteurActifParDefaut() {
        var c = CapteurEntity.creer(UUID.randomUUID(), "user", UUID.randomUUID(),
                "Sol", "HUMIDITE", "%", T0);
        assertThat(c.isActif()).isTrue();
        assertThat(c.getCreeLe()).isEqualTo(T0);
    }

    @Test
    void modifierChangeLesChamps() {
        var c = CapteurEntity.creer(UUID.randomUUID(), "user", UUID.randomUUID(),
                "Sol", "HUMIDITE", "%", T0);
        c.modifier("Nouveau", "TEMPERATURE", "°C", false, T0.plusSeconds(60));
        assertThat(c.getNom()).isEqualTo("Nouveau");
        assertThat(c.isActif()).isFalse();
    }

    @Test
    void peutChangerPuisSupprimerAssociationSansPerdreIdentite() {
        var initialParcel = UUID.randomUUID();
        var newParcel = UUID.randomUUID();
        var c = CapteurEntity.creer(UUID.randomUUID(), "user", initialParcel,
                "Sol", "SOIL_MOISTURE", "%", T0);
        var id = c.getId();
        c.associer(newParcel, T0.plusSeconds(60));
        assertThat(c.getParcelleId()).isEqualTo(newParcel);
        c.associer(null, T0.plusSeconds(120));
        assertThat(c.getParcelleId()).isNull();
        assertThat(c.getId()).isEqualTo(id);
    }
}
