package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.entities.RappelEntity;
import ma.ardalkhair.notification.enums.StatutRappel;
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
class RappelServiceTest {

    @Mock RappelRepository rappelRepo;
    @Mock NotificationService notifService;
    RappelService service;

    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    @BeforeEach
    void setUp() { service = new RappelService(rappelRepo, notifService, 60); }

    private RappelEntity rappelDu(Instant declencherA) {
        return RappelEntity.planifier(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), declencherA, declencherA.minusSeconds(60));
    }

    @Test
    void rappel_du_genere_notification() {
        // declencherA = 10 secondes dans le passé (bien dans la fenêtre de 60 min)
        Instant maintenant = Instant.now();
        var r = rappelDu(maintenant.minusSeconds(10));
        when(rappelRepo.findByStatutAndDeclencherALessThanEqual(eq(StatutRappel.PENDING), any()))
                .thenReturn(List.of(r));
        when(rappelRepo.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(rappelRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(notifService.creer(any())).thenAnswer(inv -> inv.getArgument(0));

        int envoyes = service.traiterRappelsDus();

        assertThat(envoyes).isEqualTo(1);
        verify(notifService).creer(any());
    }

    @Test
    void rappel_expire_ne_genere_pas_notification() {
        // declencherA 90 min dans le passé → expiré (seuil = 60 min)
        var r = rappelDu(Instant.now().minus(Duration.ofMinutes(90)));
        when(rappelRepo.findByStatutAndDeclencherALessThanEqual(eq(StatutRappel.PENDING), any()))
                .thenReturn(List.of(r));
        when(rappelRepo.save(any())).thenReturn(r);

        int envoyes = service.traiterRappelsDus();

        assertThat(envoyes).isEqualTo(0);
        verify(notifService, never()).creer(any());
        assertThat(r.getStatut()).isEqualTo(StatutRappel.EXPIRE);
    }

    @Test
    void aucun_rappel_retourne_zero() {
        when(rappelRepo.findByStatutAndDeclencherALessThanEqual(any(), any())).thenReturn(List.of());
        assertThat(service.traiterRappelsDus()).isEqualTo(0);
    }
}
