package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.dtos.response.NotificationResponse;
import ma.ardalkhair.notification.dtos.response.PageNotificationResponse;
import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.StatutNotification;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.exceptions.NotificationAccessDeniedException;
import ma.ardalkhair.notification.exceptions.NotificationNotFoundException;
import ma.ardalkhair.notification.repositories.NotificationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    /** UC-NOT-001 : liste paginée des notifications du destinataire authentifié. */
    public PageNotificationResponse lister(UUID destinataireId,
                                            TypeNotification type,
                                            Priorite priorite,
                                            StatutNotification statut,
                                            int page, int taille) {
        int tailleBornee = Math.min(Math.max(taille, 1), 100);
        int pageBornee   = Math.max(page, 0);
        var pg = repository.findByFiltre(destinataireId, type, priorite, statut,
                PageRequest.of(pageBornee, tailleBornee));
        return new PageNotificationResponse(
                pg.getContent().stream().map(NotificationResponse::from).toList(),
                pageBornee, tailleBornee, pg.getTotalElements());
    }

    /** UC-NOT-002 : détail d'une notification — isolée au destinataire (RN-NOT-006). */
    public NotificationResponse consulterParId(UUID destinataireId, UUID id) {
        var entity = repository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        if (!entity.appartientA(destinataireId))
            throw new NotificationAccessDeniedException(id); // 403 — pas 404 (RN-NOT-009)
        return NotificationResponse.from(entity);
    }

    /** UC-NOT-003 : compteur de notifications non lues. */
    public long compterNonLues(UUID destinataireId) {
        return repository.countNonLuesByDest(destinataireId);
    }

    /** UC-NOT-004 : marquage individuel, idempotent (RN-NOT-011, RN-NOT-012). */
    @Transactional
    public NotificationResponse marquerLue(UUID destinataireId, UUID id) {
        var entity = repository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        if (!entity.appartientA(destinataireId))
            throw new NotificationAccessDeniedException(id);
        // Idempotent — si déjà LUE, aucune écriture
        if (entity.estNonLue()) {
            entity.marquerCommeLue(Instant.now());
            repository.save(entity);
        }
        return NotificationResponse.from(entity);
    }

    /** UC-NOT-005 : marquer toutes les NON_LUE comme LUE (RN-NOT-013). */
    @Transactional
    public int marquerToutesLues(UUID destinataireId) {
        return repository.marquerToutesLues(destinataireId, Instant.now());
    }

    // --- Utilisé en interne par EvenementService ---

    @Transactional
    public NotificationEntity creer(NotificationEntity entity) {
        return repository.save(entity);
    }

    public boolean existeDejaParSourceEtDest(UUID sourceEvenementId, UUID destinataireId) {
        return repository.existsBySourceEvenementIdAndDestinataire(sourceEvenementId, destinataireId);
    }
}
