package ma.ardalkhair.irrigation.repositories;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.IrrigationPlanHistory;

public interface IrrigationPlanHistoryRepository extends JpaRepository<IrrigationPlanHistory, UUID> { }
