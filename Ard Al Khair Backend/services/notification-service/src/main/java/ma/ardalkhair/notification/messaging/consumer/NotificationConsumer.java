package ma.ardalkhair.notification.messaging.consumer;

import com.rabbitmq.client.Channel;
import ma.ardalkhair.notification.config.RabbitConfig;
import ma.ardalkhair.notification.messaging.events.EvenementEntrantDto;
import ma.ardalkhair.notification.services.EvenementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);

    private final EvenementService evenementService;

    public NotificationConsumer(EvenementService evenementService) {
        this.evenementService = evenementService;
    }

    @RabbitListener(queues = RabbitConfig.NOTIFICATION_QUEUE,
                    containerFactory = "rabbitListenerContainerFactory",
                    ackMode = "MANUAL")
    public void traiter(EvenementEntrantDto dto,
                 Channel channel,
                 @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        if (!estValide(dto)) {
            log.warn("Message invalide recu — envoi en DLQ");
            channel.basicReject(deliveryTag, false);
            return;
        }

        try {
            var notifications = evenementService.traiter(dto);

            // Rappels : INTERVENTION_PLANIFIEE
            if ("INTERVENTION_PLANIFIEE".equals(dto.typeEvenement())
                    && dto.interventionId() != null
                    && dto.datePrevueIso() != null
                    && !notifications.isEmpty()) {
                var notif = notifications.get(0);
                evenementService.planifierRappel(
                        notif.getId(), notif.getDestinataire(),
                        dto.interventionId(),
                        Instant.parse(dto.datePrevueIso()));
            }

            // Annulations : INTERVENTION_ANNULEE ou INTERVENTION_REALISEE
            if (("INTERVENTION_ANNULEE".equals(dto.typeEvenement())
                    || "INTERVENTION_REALISEE".equals(dto.typeEvenement()))
                    && dto.interventionId() != null) {
                evenementService.annulerRappels(dto.interventionId());
            }

            channel.basicAck(deliveryTag, false);

        } catch (DataIntegrityViolationException e) {
            // Contrainte UNIQUE = doublon concurrent → ack silencieux
            log.debug("Doublon concurrent pour cle={}", dto.cleIdempotence());
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("Erreur traitement evenement cle={} : {}", dto.cleIdempotence(), e.getMessage());
            channel.basicReject(deliveryTag, false);
        }
    }

    private boolean estValide(EvenementEntrantDto d) {
        if (d == null || d.sourceEvenementId() == null || d.correlationId() == null
                || d.destinataires() == null || d.destinataires().isEmpty()
                || d.destinataires().stream().anyMatch(java.util.Objects::isNull)) return false;
        if ("REPORT_GENERATED".equals(d.typeEvenement()) || "REPORT_DOWNLOADED".equals(d.typeEvenement())) {
            String action = "REPORT_GENERATED".equals(d.typeEvenement()) ? "generated" : "downloaded";
            return "history-service".equals(d.serviceProducteur())
                    && d.destinataires().size() == 1
                    && d.correlationId().toString().equals(d.referenceObjet())
                    && ("report_" + action + ":" + d.referenceObjet()).equals(d.cleIdempotence())
                    && ("report." + action + ".title").equals(d.titreKey())
                    && ("report." + action + ".message").equals(d.messageKey())
                    && d.typeNotification() != null && d.priorite() != null;
        }
        return d.typeEvenement() != null
                && d.cleIdempotence() != null && !d.cleIdempotence().isBlank()
                && d.serviceProducteur() != null && !d.serviceProducteur().isBlank()
                && d.typeNotification() != null
                && d.priorite() != null
                && d.titreKey() != null
                && d.messageKey() != null;
    }
}
