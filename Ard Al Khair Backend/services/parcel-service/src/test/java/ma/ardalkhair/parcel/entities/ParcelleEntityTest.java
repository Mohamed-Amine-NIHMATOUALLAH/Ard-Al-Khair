package ma.ardalkhair.parcel.entities;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests des invariants métier de ParcelleEntity.
 * Remplace l'ancien ParcelleTest (record Parcelle supprimé lors de la migration layered).
 */
class ParcelleEntityTest {

    private static final Instant T0 = Instant.parse("2026-12-10T10:00:00Z");

    @Test
    void refuseLesCoordonneesHorsBornes() {
        assertThatThrownBy(() -> ParcelleEntity.creer(UUID.randomUUID(), "user", "Parcelle",
                BigDecimal.ONE, "Rabat", new BigDecimal("91"), new BigDecimal("-6"), T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refuseUneCoordonneeSansSaPaire() {
        assertThatThrownBy(() -> ParcelleEntity.creer(UUID.randomUUID(), "user", "Parcelle",
                BigDecimal.ONE, "Rabat", new BigDecimal("34"), null, T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void accepteCoordonneesDansLesLimites() {
        var e = ParcelleEntity.creer(UUID.randomUUID(), "user", "Parcelle",
                BigDecimal.ONE, "Rabat", new BigDecimal("33.9"), new BigDecimal("-5.0"), T0);
        assert e.getId() != null;
    }

    @Test
    void accepteSansCoordonnees() {
        var e = ParcelleEntity.creer(UUID.randomUUID(), "user", "Parcelle",
                BigDecimal.ONE, "Rabat", null, null, T0);
        assert e.getLatitude() == null && e.getLongitude() == null;
    }
}
