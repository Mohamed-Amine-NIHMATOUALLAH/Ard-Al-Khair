package ma.ardalkhair.access.domain.model;

import java.time.Instant;
import ma.ardalkhair.access.entities.AuthentificationRecente;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthentificationRecenteTest {
    @Test
    void exigeUneDateNonFutureDansLaFenetre() {
        var now = Instant.parse("2026-11-29T12:00:00Z");
        assertThat(AuthentificationRecente.estValide(null, now)).isFalse();
        assertThat(AuthentificationRecente.estValide(now.plusSeconds(1), now)).isFalse();
        assertThat(AuthentificationRecente.estValide(now.minusSeconds(301), now)).isFalse();
        assertThat(AuthentificationRecente.estValide(now.minusSeconds(300), now)).isTrue();
    }
}
