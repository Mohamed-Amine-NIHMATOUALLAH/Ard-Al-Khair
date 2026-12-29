package ma.ardalkhair.irrigation.repositories;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import java.util.Collection;

public interface IrrigationCalculationJobRepository extends JpaRepository<IrrigationCalculationJob, UUID> {
    Optional<IrrigationCalculationJob> findByIdAndOwnerSubject(UUID id, String ownerSubject);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select job from IrrigationCalculationJob job where job.id = :id")
    Optional<IrrigationCalculationJob> lockById(UUID id);
    Page<IrrigationCalculationJob> findByReviewEmail(String reviewEmail, Pageable pageable);
    Page<IrrigationCalculationJob> findByReviewEmailIn(Collection<String> reviewEmails, Pageable pageable);
    Page<IrrigationCalculationJob> findByOwnerSubjectAndParcelId(String ownerSubject, UUID parcelId, Pageable pageable);
    Page<IrrigationCalculationJob> findByOwnerSubjectAndParcelIdAndOperation(
            String ownerSubject, UUID parcelId, CalculationOperation operation, Pageable pageable);
    Optional<IrrigationCalculationJob> findFirstByOwnerSubjectAndParcelIdOrderByCreatedAtDesc(
            String ownerSubject, UUID parcelId);
    List<IrrigationCalculationJob> findByOwnerSubjectAndParcelIdAndStatusInOrderByCreatedAtDesc(
            String ownerSubject, UUID parcelId, Collection<CalculationStatus> statuses);
    List<IrrigationCalculationJob> findTop100ByStatusInAndExpiresAtBeforeOrderByExpiresAtAsc(
            List<CalculationStatus> statuses, Instant now);
}
