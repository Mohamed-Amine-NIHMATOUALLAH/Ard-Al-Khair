package ma.ardalkhair.parcel.domain.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ParcelleTest {
    @Test void refuseLesCoordonneesHorsBornes() {
        assertThatThrownBy(() -> new Parcelle(UUID.randomUUID(), "user", "Parcelle", BigDecimal.ONE, "Rabat",
                new BigDecimal("91"), new BigDecimal("-6"), Instant.now(), Instant.now(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test void refuseUneCoordonneeSansSaPaire() {
        assertThatThrownBy(() -> new Parcelle(UUID.randomUUID(), "user", "Parcelle", BigDecimal.ONE, "Rabat",
                new BigDecimal("34"), null, Instant.now(), Instant.now(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
