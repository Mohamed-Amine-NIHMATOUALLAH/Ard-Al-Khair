package ma.ardalkhair.irrigation.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.IrrigationPlan;
import ma.ardalkhair.irrigation.enums.PlanStatus;

public interface IrrigationPlanRepository extends JpaRepository<IrrigationPlan, UUID> {
    Optional<IrrigationPlan> findByIdAndOwnerSubject(UUID id, String ownerSubject);
    Page<IrrigationPlan> findByOwnerSubjectAndParcelId(String ownerSubject, UUID parcelId, Pageable pageable);
    List<IrrigationPlan> findByOwnerSubjectAndRevisesPlanIdAndStatus(
            String ownerSubject, UUID revisesPlanId, PlanStatus status);
}
