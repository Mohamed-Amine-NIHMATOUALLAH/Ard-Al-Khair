package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.entities.RappelEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.StatutRappel;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.repositories.RappelRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Déclenche les rappels planifiés. Exécuté périodiquement.
 * RN-NOT-020 à RN-NOT-022.
 */
@Service
public class RappelService {

    private static final Logger log = LoggerFactory.getLogger(RappelService.class);

    private final RappelRepository rappelRepository;
    private final NotificationService notificationService;
    private final Duration expirationRappel;

    public RappelService(RappelRepository rappelRepository,
                          NotificationService notificationService,
                          @Value("${notification.rappel.expiration-minutes:60}") int expirationMin) {
        this.rappelRepository    = rappelRepository;
        this.notificationService = notificationService;
        this.expirationRappel    = Duration.ofMinutes(expirationMin);
    }

    /**
     * Déclenche tous les rappels PENDING dont l'heure est passée.
     * Expire ceux trop anciens. Protège contre les envois multiples via @Version.
     */
    @Transactional
    public int traiterRappelsDus() {
        var maintenant = Instant.now();
        var candidats = rappelRepository.findByStatutAndDeclencherALessThanEqual(
                StatutRappel.PENDING, maintenant);
        int envoyes = 0;

        for (RappelEntity rappel : candidats) {
            // Expiration (RN-NOT-021)
            if (maintenant.isAfter(rappel.getDeclencherA().plus(expirationRappel))) {
                rappel.setStatut(StatutRappel.EXPIRE);
                rappelRepository.save(rappel);
                continue;
            }
            // Transition PENDING → PROCESSING (protection concurrence RN-NOT-022)
            try {
                rappel.setStatut(StatutRappel.PROCESSING);
                rappelRepository.saveAndFlush(rappel);
                creerNotificationRappel(rappel);
                rappel.setStatut(StatutRappel.ENVOYE);
                rappelRepository.save(rappel);
                envoyes++;
            } catch (OptimisticLockingFailureException e) {
                log.debug("Rappel {} déjà traité par une autre instance", rappel.getId());
            } catch (Exception e) {
                log.error("Erreur envoi rappel {} : {}", rappel.getId(), e.getMessage());
                rappel.setStatut(StatutRappel.PENDING); // remettre pour retry
            }
        }
        return envoyes;
    }

    private void creerNotificationRappel(RappelEntity rappel) {
        var entity = NotificationEntity.creer(
                rappel.getDestinataire(),
                TypeNotification.INTERVENTION,
                Priorite.AVERTISSEMENT,
                "notification.rappel.intervention.titre",
                "notification.rappel.intervention.message",
                null,
                rappel.getId(),           // sourceEvenementId = UUID du rappel
                "notification-service",
                rappel.getInterventionId().toString(),
                Instant.now());
        notificationService.creer(entity);
    }
}
