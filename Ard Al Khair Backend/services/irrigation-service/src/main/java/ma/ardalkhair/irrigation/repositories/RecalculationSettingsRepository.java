package ma.ardalkhair.irrigation.repositories;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.RecalculationSettings;

public interface RecalculationSettingsRepository extends JpaRepository<RecalculationSettings, UUID> {
    Optional<RecalculationSettings> findByOwnerSubjectAndParcelId(String ownerSubject, UUID parcelId);
    List<RecalculationSettings> findTop100ByEnabledTrueAndNextDueAtBeforeOrderByNextDueAtAsc(Instant now);
}
