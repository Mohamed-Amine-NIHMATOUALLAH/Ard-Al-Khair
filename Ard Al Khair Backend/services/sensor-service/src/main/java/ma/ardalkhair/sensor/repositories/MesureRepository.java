package ma.ardalkhair.sensor.repositories;

import java.util.List;
import java.util.UUID;
import ma.ardalkhair.sensor.entities.MesureEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MesureRepository extends JpaRepository<MesureEntity, UUID> {
    List<MesureEntity> findAllByCapteurIdOrderByMesureeLeDesc(UUID capteurId);
}
