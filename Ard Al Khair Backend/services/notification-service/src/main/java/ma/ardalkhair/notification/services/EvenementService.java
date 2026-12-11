package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.entities.InboxEntity;
import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.entities.RappelEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.messaging.events.EvenementEntrantDto;
import ma.ardalkhair.notification.repositories.InboxRepository;
import ma.ardalkhair.notification.repositories.RappelRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Orchestre la création de notifications depuis les événements métier entrants.
 * Garantit l'idempotence via le Transactional Inbox (RN-NOT-018).
 */
@Service
public class EvenementService {

    private static final Logger log = LoggerFactory.getLogger(EvenementService.class);

    private final NotificationService notificationService;
    private final InboxRepository inboxRepository;
    private final RappelRepository rappelRepository;
    private final Duration delaiRappel;

    public EvenementService(NotificationService notificationService,
                             InboxRepository inboxRepository,
                             RappelRepository rappelRepository,
                             @Value("${notification.rappel.delai-heures:24}") int delaiHeures) {
        this.notificationService = notificationService;
        this.inboxRepository     = inboxRepository;
        this.rappelRepository    = rappelRepository;
        this.delaiRappel         = Duration.ofHours(delaiHeures);
    }

    /**
     * Traite un événement entrant dans une transaction atomique.
     * — Vérifie l'idempotence via inbox.
     * — Crée les notifications pour chaque destinataire.
     * — Marque l'inbox TRAITE.
     *
     * @return la liste des notifications créées (vide si doublon)
     */
    @Transactional
    public List<NotificationEntity> traiter(EvenementEntrantDto dto) {
        // Déduplication RN-NOT-018 : doublon déjà traité ?
        if (inboxRepository.existsByCleIdempotenceAndStatut(dto.cleIdempotence(), "TRAITE")) {
            log.debug("Événement déjà traité : {}", dto.cleIdempotence());
            return List.of();
        }

        var inbox = InboxEntity.creer(
                dto.cleIdempotence(), dto.serviceProducteur(),
                dto.typeEvenement(), dto.referenceObjet(),
                dto.correlationId(), Instant.now());
        inboxRepository.save(inbox);

        List<NotificationEntity> created = new ArrayList<>();
        for (UUID dest : dto.destinataires()) {
            if (notificationService.existeDejaParSourceEtDest(dto.sourceEvenementId(), dest))
                continue;
            var entity = NotificationEntity.creer(
                    dest, dto.typeNotification(), dto.priorite(),
                    dto.titreKey(), dto.messageKey(), dto.parametresJson(),
                    dto.sourceEvenementId(), dto.serviceProducteur(),
                    dto.referenceObjet(), Instant.now());
            created.add(notificationService.creer(entity));
        }

        inboxRepository.marquerTraite(dto.cleIdempotence(), Instant.now());
        return created;
    }

    /**
     * Planifie un rappel DELAI_RAPPEL avant datePrevue pour une intervention.
     * Annule tout rappel existant pour cette intervention (D1).
     */
    @Transactional
    public void planifierRappel(UUID notificationId, UUID destinataireId,
                                 UUID interventionId, Instant datePrevue) {
        rappelRepository.annulerByInterventionId(interventionId);
        Instant declencherA = datePrevue.minus(delaiRappel);
        if (!declencherA.isAfter(Instant.now())) return; // passé → ne pas planifier
        rappelRepository.save(
                RappelEntity.planifier(notificationId, destinataireId,
                        interventionId, declencherA, Instant.now()));
    }

    /** Annule tous les rappels PENDING d'une intervention (ANNULEE / REALISEE). */
    @Transactional
    public void annulerRappels(UUID interventionId) {
        rappelRepository.annulerByInterventionId(interventionId);
    }
}
