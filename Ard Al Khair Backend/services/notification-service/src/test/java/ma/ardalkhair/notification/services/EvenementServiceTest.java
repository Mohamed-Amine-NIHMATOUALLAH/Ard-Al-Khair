package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.messaging.events.EvenementEntrantDto;
import ma.ardalkhair.notification.repositories.InboxRepository;
import ma.ardalkhair.notification.repositories.RappelRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EvenementServiceTest {

    @Mock NotificationService notifService;
    @Mock InboxRepository inboxRepo;
    @Mock RappelRepository rappelRepo;
    EvenementService service;

    private static final UUID DEST = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    @BeforeEach
    void setUp() { service = new EvenementService(notifService, inboxRepo, rappelRepo, 24); }

    private EvenementEntrantDto unevent(String cle) {
        return new EvenementEntrantDto("v1", cle, UUID.randomUUID(),
                "disease-service", "ANALYSE_TERMINEE",
                TypeNotification.DIAGNOSTIC, Priorite.AVERTISSEMENT,
                "k.titre", "k.msg", null, null,
                List.of(DEST), UUID.randomUUID(), null, null);
    }

    @Test
    void traiter_evenement_valide_cree_notification() {
        when(inboxRepo.existsByCleIdempotenceAndStatut(any(), any())).thenReturn(false);
        when(notifService.existeDejaParSourceEtDest(any(), any())).thenReturn(false);
        when(notifService.creer(any())).thenAnswer(inv -> inv.getArgument(0));

        var result = service.traiter(unevent("cle-001"));

        assertThat(result).hasSize(1);
        verify(inboxRepo).marquerTraite(eq("cle-001"), any(Instant.class));
        verify(notifService).creer(any());
    }

    @Test
    void traiter_doublon_ne_cree_rien() {
        when(inboxRepo.existsByCleIdempotenceAndStatut(any(), eq("TRAITE"))).thenReturn(true);
        var result = service.traiter(unevent("cle-doublon"));
        assertThat(result).isEmpty();
        verify(notifService, never()).creer(any());
    }

    @Test
    void planifier_rappel_dans_futur_cree_rappel() {
        when(rappelRepo.annulerByInterventionId(any())).thenReturn(0);
        when(rappelRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        UUID notifId = UUID.randomUUID();
        UUID interventionId = UUID.randomUUID();
        Instant datePrevue = Instant.now().plus(Duration.ofHours(48));

        service.planifierRappel(notifId, DEST, interventionId, datePrevue);

        verify(rappelRepo).save(argThat(r -> r.getStatut().name().equals("PENDING")));
    }

    @Test
    void planifier_rappel_passe_ne_cree_rien() {
        when(rappelRepo.annulerByInterventionId(any())).thenReturn(0);
        UUID interventionId = UUID.randomUUID();
        Instant datePrevue = Instant.now().minus(Duration.ofHours(1));

        service.planifierRappel(UUID.randomUUID(), DEST, interventionId, datePrevue);

        verify(rappelRepo, never()).save(any());
    }

    @Test
    void annuler_rappels_delegue_au_repo() {
        UUID id = UUID.randomUUID();
        service.annulerRappels(id);
        verify(rappelRepo).annulerByInterventionId(id);
    }
}
