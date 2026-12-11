package ma.ardalkhair.notification.messaging.events;

import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.TypeNotification;

import java.util.List;
import java.util.UUID;

/**
 * Contrat de message RabbitMQ entrant v1.
 * Champs interventionId et datePrevueIso optionnels pour INTERVENTION_PLANIFIEE.
 */
public record EvenementEntrantDto(
        String version,
        String cleIdempotence,
        UUID sourceEvenementId,
        String serviceProducteur,
        String typeEvenement,
        TypeNotification typeNotification,
        Priorite priorite,
        String titreKey,
        String messageKey,
        String parametresJson,
        String referenceObjet,
        List<UUID> destinataires,
        UUID correlationId,
        UUID interventionId,
        String datePrevueIso
) {}
