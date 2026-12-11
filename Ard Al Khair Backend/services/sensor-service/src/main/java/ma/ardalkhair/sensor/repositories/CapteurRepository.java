package ma.ardalkhair.sensor.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.sensor.entities.CapteurEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CapteurRepository extends JpaRepository<CapteurEntity, UUID> {
    List<CapteurEntity> findAllByProprietaireOrderByCreeLeDesc(String proprietaire);
    Optional<CapteurEntity> findByIdAndProprietaire(UUID id, String proprietaire);
    void deleteByIdAndProprietaire(UUID id, String proprietaire);
}
