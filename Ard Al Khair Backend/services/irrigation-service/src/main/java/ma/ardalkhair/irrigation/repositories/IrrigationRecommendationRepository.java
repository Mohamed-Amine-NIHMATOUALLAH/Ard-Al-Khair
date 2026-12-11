package ma.ardalkhair.irrigation.repositories;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.IrrigationRecommendation;

public interface IrrigationRecommendationRepository extends JpaRepository<IrrigationRecommendation, UUID> {
    Optional<IrrigationRecommendation> findByCalculationJob_Id(UUID jobId);
    Page<IrrigationRecommendation> findByOwnerSubjectAndParcelId(
            String ownerSubject, UUID parcelId, Pageable pageable);
    Optional<IrrigationRecommendation> findFirstByOwnerSubjectAndParcelIdOrderByCreatedAtDesc(
            String ownerSubject, UUID parcelId);
}
