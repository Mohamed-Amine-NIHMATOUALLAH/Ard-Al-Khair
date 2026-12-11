package ma.ardalkhair.irrigation.repositories;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.RecalculationHistory;

public interface RecalculationHistoryRepository extends JpaRepository<RecalculationHistory, UUID> {
    Page<RecalculationHistory> findByOwnerSubjectAndParcelId(
            String ownerSubject, UUID parcelId, Pageable pageable);
}
