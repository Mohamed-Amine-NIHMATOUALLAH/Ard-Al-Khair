package ma.ardalkhair.parcel.repositories;

import ma.ardalkhair.parcel.entities.ParcelleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParcelleRepository extends JpaRepository<ParcelleEntity, UUID> {
    List<ParcelleEntity> findAllByProprietaireOrderByCreeLeDesc(String proprietaire);
    Optional<ParcelleEntity> findByIdAndProprietaire(UUID id, String proprietaire);
    void deleteByIdAndProprietaire(UUID id, String proprietaire);
}
