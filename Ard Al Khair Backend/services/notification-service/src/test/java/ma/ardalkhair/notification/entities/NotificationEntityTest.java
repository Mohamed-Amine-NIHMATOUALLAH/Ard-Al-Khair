package ma.ardalkhair.notification.entities;

import ma.ardalkhair.notification.enums.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class NotificationEntityTest {

    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-09T10:05:00Z");

    private NotificationEntity creer(UUID dest) {
        return NotificationEntity.creer(dest, TypeNotification.DIAGNOSTIC, Priorite.INFO,
                "k.titre", "k.msg", null, UUID.randomUUID(), "disease-service", null, T0);
    }

    @Test
    void statut_initial_non_lue() {
        assertThat(creer(UUID.randomUUID()).getStatut()).isEqualTo(StatutNotification.NON_LUE);
    }

    @Test
    void date_lecture_null_a_la_creation() {
        assertThat(creer(UUID.randomUUID()).getDateLecture()).isNull();
    }

    @Test
    void marquer_lue_change_statut_et_date() {
        var n = creer(UUID.randomUUID());
        n.marquerCommeLue(T1);
        assertThat(n.getStatut()).isEqualTo(StatutNotification.LUE);
        assertThat(n.getDateLecture()).isEqualTo(T1);
    }

    @Test
    void marquer_lue_idempotent() {
        var n = creer(UUID.randomUUID());
        n.marquerCommeLue(T1);
        n.marquerCommeLue(T1.plusSeconds(10)); // 2ème appel — date ne change pas
        assertThat(n.getDateLecture()).isEqualTo(T1);
    }

    @Test
    void appartient_a_correct() {
        var dest = UUID.randomUUID();
        var n = creer(dest);
        assertThat(n.appartientA(dest)).isTrue();
        assertThat(n.appartientA(UUID.randomUUID())).isFalse();
    }

    @Test
    void est_non_lue_initial() {
        assertThat(creer(UUID.randomUUID()).estNonLue()).isTrue();
    }

    @Test
    void est_non_lue_false_apres_lecture() {
        var n = creer(UUID.randomUUID());
        n.marquerCommeLue(T1);
        assertThat(n.estNonLue()).isFalse();
    }
}
