package ma.ardalkhair.sensor.infrastructure.persistence;
import java.util.*; import org.springframework.data.jpa.repository.JpaRepository;
interface CapteurRepository extends JpaRepository<CapteurEntity,UUID> {
 List<CapteurEntity> findAllByProprietaireOrderByCreeLeDesc(String proprietaire);
 Optional<CapteurEntity> findByIdAndProprietaire(UUID id,String proprietaire);
 void deleteByIdAndProprietaire(UUID id,String proprietaire);
}
