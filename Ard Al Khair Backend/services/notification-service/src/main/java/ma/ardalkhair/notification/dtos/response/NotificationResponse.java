package ma.ardalkhair.notification.dtos.response;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.*;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        TypeNotification typeNotification,
        Priorite priorite,
        StatutNotification statut,
        CanalNotification canal,
        String titreKey,
        String messageKey,
        String parametresJson,
        String referenceObjet,
        Instant dateCreation,
        Instant dateLecture
) {
    public static NotificationResponse from(NotificationEntity e) {
        return new NotificationResponse(
                e.getId(), e.getTypeNotification(), e.getPriorite(),
                e.getStatut(), e.getCanal(), e.getTitreKey(), e.getMessageKey(),
                e.getParametresJson(), e.getReferenceObjet(),
                e.getDateCreation(), e.getDateLecture());
    }
}
