package ma.ardalkhair.notification.repositories;

import ma.ardalkhair.notification.entities.RappelEntity;
import ma.ardalkhair.notification.enums.StatutRappel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RappelRepository extends JpaRepository<RappelEntity, UUID> {

    Optional<RappelEntity> findByInterventionId(UUID interventionId);

    @Query("SELECT r FROM RappelEntity r WHERE r.statut = :statut AND r.declencherA <= :ts")
    List<RappelEntity> findByStatutAndDeclencherALessThanEqual(
            @Param("statut") StatutRappel statut,
            @Param("ts") Instant maintenant);

    @Modifying
    @Query("""
        UPDATE RappelEntity r
        SET r.statut = ma.ardalkhair.notification.enums.StatutRappel.ANNULE,
            r.version = r.version + 1
        WHERE r.interventionId = :id
          AND r.statut = ma.ardalkhair.notification.enums.StatutRappel.PENDING
        """)
    int annulerByInterventionId(@Param("id") UUID interventionId);
}
