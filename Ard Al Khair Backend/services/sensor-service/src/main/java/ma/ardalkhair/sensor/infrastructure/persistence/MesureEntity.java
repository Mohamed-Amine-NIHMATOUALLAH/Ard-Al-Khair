package ma.ardalkhair.sensor.infrastructure.persistence;
import java.math.BigDecimal; import java.time.Instant; import java.util.UUID; import jakarta.persistence.*;
@Entity @Table(name="sensor_measurement") class MesureEntity {
 @Id UUID id; @Column(name="sensor_id",nullable=false) UUID capteurId; @Column(nullable=false,precision=16,scale=6) BigDecimal valeur;
 @Column(name="measured_at",nullable=false) Instant mesureeLe; @Column(name="created_at",nullable=false) Instant creeeLe;
}
