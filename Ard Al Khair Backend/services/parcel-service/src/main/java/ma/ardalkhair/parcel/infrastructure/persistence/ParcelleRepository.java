package ma.ardalkhair.parcel.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ParcelleRepository extends JpaRepository<ParcelleEntity, UUID> {
    List<ParcelleEntity> findAllByProprietaireOrderByCreeLeDesc(String proprietaire);
    Optional<ParcelleEntity> findByIdAndProprietaire(UUID id, String proprietaire);
    void deleteByIdAndProprietaire(UUID id, String proprietaire);
}
