package ma.ardalkhair.notification.entities;

import ma.ardalkhair.notification.enums.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/** Tests de couverture pour InboxEntity et RappelEntity. */
class EntityCoverageTest {

    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    // --- InboxEntity ---
    @Test
    void inboxEntity_creer_et_marquerTraite() {
        var e = InboxEntity.creer("cle-001", "disease-service", "ANALYSE", null,
                UUID.randomUUID(), T0);
        assertThat(e.getCleIdempotence()).isEqualTo("cle-001");
        assertThat(e.getStatut()).isEqualTo("EN_TRAITEMENT");
        e.marquerTraite(T0.plusSeconds(1));
        assertThat(e.getStatut()).isEqualTo("TRAITE");
    }

    @Test
    void inboxEntity_marquerEchec() {
        var e = InboxEntity.creer("cle-002", "sensor-service", "MESURE", "ref-1",
                UUID.randomUUID(), T0);
        e.marquerEchec("Timeout", 1, T0.plusSeconds(5));
        assertThat(e.getStatut()).isEqualTo("ECHEC");
        assertThat(e.getTentatives()).isEqualTo(1);
    }

    @Test
    void inboxEntity_tronque_erreur_longue() {
        var longErr = "X".repeat(600);
        var e = InboxEntity.creer("cle-003", "s", "T", null, UUID.randomUUID(), T0);
        e.marquerEchec(longErr, 1, T0.plusSeconds(1));
        assertThat(e.getStatut()).isEqualTo("ECHEC");
    }

    // --- RappelEntity ---
    @Test
    void rappelEntity_planifier_et_getters() {
        var notifId = UUID.randomUUID();
        var destId = UUID.randomUUID();
        var interventionId = UUID.randomUUID();
        var declencherA = T0.plusSeconds(3600);
        var r = RappelEntity.planifier(notifId, destId, interventionId, declencherA, T0);
        assertThat(r.getStatut()).isEqualTo(StatutRappel.PENDING);
        assertThat(r.getNotificationId()).isEqualTo(notifId);
        assertThat(r.getDestinataire()).isEqualTo(destId);
        assertThat(r.getInterventionId()).isEqualTo(interventionId);
        assertThat(r.getDeclencherA()).isEqualTo(declencherA);
    }

    @Test
    void rappelEntity_peut_etre_declenche_si_pending_et_passe() {
        var r = RappelEntity.planifier(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), T0.minusSeconds(1), T0.minusSeconds(60));
        assertThat(r.peutEtreDeclenche(T0)).isTrue();
    }

    @Test
    void rappelEntity_pas_declenche_si_dans_futur() {
        var r = RappelEntity.planifier(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), T0.plusSeconds(3600), T0);
        assertThat(r.peutEtreDeclenche(T0)).isFalse();
    }

    @Test
    void rappelEntity_pas_declenche_si_non_pending() {
        var r = RappelEntity.planifier(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), T0.minusSeconds(1), T0.minusSeconds(60));
        r.setStatut(StatutRappel.ANNULE);
        assertThat(r.peutEtreDeclenche(T0)).isFalse();
    }

    @Test
    void rappelEntity_setStatut() {
        var r = RappelEntity.planifier(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), T0, T0);
        r.setStatut(StatutRappel.ENVOYE);
        assertThat(r.getStatut()).isEqualTo(StatutRappel.ENVOYE);
    }
}
