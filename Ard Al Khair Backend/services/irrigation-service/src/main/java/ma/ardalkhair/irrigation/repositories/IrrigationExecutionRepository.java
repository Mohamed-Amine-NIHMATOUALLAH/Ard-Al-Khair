package ma.ardalkhair.irrigation.repositories;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.IrrigationExecution;

public interface IrrigationExecutionRepository extends JpaRepository<IrrigationExecution, UUID> {
    Page<IrrigationExecution> findByOwnerSubjectAndParcelId(
            String ownerSubject, UUID parcelId, Pageable pageable);
    boolean existsByPlan_Id(UUID planId);
}
