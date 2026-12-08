package ma.ardalkhair.sensor.infrastructure.persistence;
import java.util.*; import org.springframework.data.jpa.repository.JpaRepository;
interface MesureRepository extends JpaRepository<MesureEntity,UUID> { List<MesureEntity> findAllByCapteurIdOrderByMesureeLeDesc(UUID capteurId); }
