package ma.ardalkhair.notification.messaging;

import com.rabbitmq.client.Channel;
import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.messaging.consumer.NotificationConsumer;
import ma.ardalkhair.notification.messaging.events.EvenementEntrantDto;
import ma.ardalkhair.notification.services.EvenementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    @Mock EvenementService evenementService;
    @Mock Channel channel;
    NotificationConsumer consumer;

    @BeforeEach
    void setUp() { consumer = new NotificationConsumer(evenementService); }

    private EvenementEntrantDto validDto(String cle) {
        return new EvenementEntrantDto("v1", cle, UUID.randomUUID(),
                "disease-service", "ANALYSE_TERMINEE",
                TypeNotification.DIAGNOSTIC, Priorite.AVERTISSEMENT,
                "k.titre", "k.msg", null, null,
                List.of(UUID.randomUUID()), UUID.randomUUID(), null, null);
    }

    private NotificationEntity uneNotif() {
        return NotificationEntity.creer(UUID.randomUUID(), TypeNotification.DIAGNOSTIC,
                Priorite.INFO, "k.t", "k.m", null,
                UUID.randomUUID(), "disease-service", null, Instant.now());
    }

    @Test
    void rapport_refuse_plusieurs_destinataires_ou_un_autre_producteur() throws IOException {
        var report = UUID.randomUUID();
        var owner = UUID.randomUUID();
        for (String producer : List.of("history-service", "disease-service")) {
            var dto = new EvenementEntrantDto("1", "report_generated:" + report, UUID.randomUUID(),
                    producer, "REPORT_GENERATED", TypeNotification.DIAGNOSTIC, Priorite.INFO,
                    "report.generated.title", "report.generated.message", null, report.toString(),
                    producer.equals("history-service") ? List.of(owner, UUID.randomUUID()) : List.of(owner),
                    report, null, null);
            consumer.traiter(dto, channel, 10L);
        }
        verify(channel, times(2)).basicReject(10L, false);
        verifyNoInteractions(evenementService);
    }

    @Test
    void message_valide_cree_notification_et_ack() throws IOException {
        var dto = validDto("cle-ok");
        when(evenementService.traiter(dto)).thenReturn(List.of(uneNotif()));
        consumer.traiter(dto, channel, 1L);
        verify(channel).basicAck(1L, false);
        verify(channel, never()).basicReject(anyLong(), anyBoolean());
    }

    @Test
    void message_null_rejete_en_dlq() throws IOException {
        consumer.traiter(null, channel, 2L);
        verify(channel).basicReject(2L, false);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    @Test
    void message_invalide_cle_vide_rejete() throws IOException {
        var dto = new EvenementEntrantDto("v1", "", UUID.randomUUID(),
                "s", "t", TypeNotification.DIAGNOSTIC, Priorite.INFO,
                "k", "k", null, null, List.of(UUID.randomUUID()), UUID.randomUUID(), null, null);
        consumer.traiter(dto, channel, 3L);
        verify(channel).basicReject(3L, false);
    }

    @Test
    void exception_service_rejete_sans_requeue() throws IOException {
        var dto = validDto("cle-err");
        when(evenementService.traiter(dto)).thenThrow(new RuntimeException("boom"));
        consumer.traiter(dto, channel, 4L);
        verify(channel).basicReject(4L, false);
    }

    @Test
    void doublon_concurrent_dataintegrity_ack_silencieux() throws IOException {
        var dto = validDto("cle-dup");
        when(evenementService.traiter(dto))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("dup"));
        consumer.traiter(dto, channel, 5L);
        verify(channel).basicAck(5L, false);
    }

    @Test
    void intervention_planifiee_planifie_rappel() throws IOException {
        var interventionId = UUID.randomUUID();
        var notif = uneNotif();
        var dto = new EvenementEntrantDto("v1", "cle-plan", UUID.randomUUID(),
                "irrigation-service", "INTERVENTION_PLANIFIEE",
                TypeNotification.INTERVENTION, Priorite.INFO,
                "k.t", "k.m", null, interventionId.toString(),
                List.of(notif.getDestinataire()), UUID.randomUUID(),
                interventionId, Instant.now().plusSeconds(86400).toString());
        when(evenementService.traiter(dto)).thenReturn(List.of(notif));
        consumer.traiter(dto, channel, 6L);
        verify(evenementService).planifierRappel(any(), any(), eq(interventionId), any(Instant.class));
        verify(channel).basicAck(6L, false);
    }

    @Test
    void intervention_annulee_annule_rappels() throws IOException {
        var interventionId = UUID.randomUUID();
        var dto = new EvenementEntrantDto("v1", "cle-ann", UUID.randomUUID(),
                "irrigation-service", "INTERVENTION_ANNULEE",
                TypeNotification.INTERVENTION, Priorite.INFO,
                "k.t", "k.m", null, null,
                List.of(UUID.randomUUID()), UUID.randomUUID(),
                interventionId, null);
        when(evenementService.traiter(dto)).thenReturn(List.of());
        consumer.traiter(dto, channel, 7L);
        verify(evenementService).annulerRappels(interventionId);
        verify(channel).basicAck(7L, false);
    }
}
