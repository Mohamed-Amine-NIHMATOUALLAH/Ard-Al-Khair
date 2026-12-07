package ma.ardalkhair.sensor.infrastructure.persistence;
import java.time.Instant; import java.util.UUID;
import jakarta.persistence.*;
@Entity @Table(name="sensor_device") class CapteurEntity {
 @Id UUID id; @Column(name="owner_subject",nullable=false) String proprietaire; @Column(name="parcel_id",nullable=false) UUID parcelleId;
 @Column(nullable=false,length=120) String name; @Column(name="sensor_type",nullable=false,length=40) String type; @Column(nullable=false,length=20) String unite;
 @Column(nullable=false) boolean active; @Column(name="created_at",nullable=false) Instant creeLe; @Column(name="updated_at",nullable=false) Instant modifieLe; @Version @Column(nullable=false) long version;
}
