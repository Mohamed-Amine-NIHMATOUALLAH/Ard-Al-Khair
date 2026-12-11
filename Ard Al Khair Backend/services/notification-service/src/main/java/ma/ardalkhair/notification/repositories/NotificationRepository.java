package ma.ardalkhair.notification.repositories;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.StatutNotification;
import ma.ardalkhair.notification.enums.TypeNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    Optional<NotificationEntity> findByIdAndDestinatairehIdIgnoreCase(UUID id, UUID destinataireId);

    @Query("""
        SELECT n FROM NotificationEntity n
        WHERE n.destinataireId = :dest
          AND (:type IS NULL OR n.typeNotification = :type)
          AND (:priorite IS NULL OR n.priorite = :priorite)
          AND (:statut IS NULL OR n.statut = :statut)
        ORDER BY n.dateCreation DESC
        """)
    Page<NotificationEntity> findByFiltre(
            @Param("dest") UUID destinataireId,
            @Param("type") TypeNotification type,
            @Param("priorite") Priorite priorite,
            @Param("statut") StatutNotification statut,
            Pageable pageable);

    @Query("SELECT COUNT(n) FROM NotificationEntity n WHERE n.destinataireId = :dest AND n.statut = ma.ardalkhair.notification.enums.StatutNotification.NON_LUE")
    long countNonLuesByDest(@Param("dest") UUID destinataireId);

    @Query("SELECT CASE WHEN COUNT(n)>0 THEN TRUE ELSE FALSE END FROM NotificationEntity n WHERE n.sourceEvenementId = :src AND n.destinataireId = :dest")
    boolean existsBySourceEvenementIdAndDestinataire(@Param("src") UUID sourceEvenementId, @Param("dest") UUID destinataireId);

    @Modifying
    @Query("""
        UPDATE NotificationEntity n
        SET n.statut = ma.ardalkhair.notification.enums.StatutNotification.LUE,
            n.dateLecture = :ts,
            n.version = n.version + 1
        WHERE n.destinataireId = :dest
          AND n.statut = ma.ardalkhair.notification.enums.StatutNotification.NON_LUE
        """)
    int marquerToutesLues(@Param("dest") UUID destinataireId, @Param("ts") Instant maintenant);
}
