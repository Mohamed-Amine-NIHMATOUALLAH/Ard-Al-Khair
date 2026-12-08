package ma.ardalkhair.parcel.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;

@Entity
@Table(name = "parcel")
@Access(AccessType.FIELD)
class ParcelleEntity {
    @Id UUID id;
    @Column(name = "owner_subject", nullable = false, length = 255) String proprietaire;
    @Column(nullable = false, length = 120) String name;
    @Column(name = "area_hectares", nullable = false, precision = 12, scale = 4) BigDecimal superficie;
    @Column(name = "location_name", nullable = false, length = 160) String localisation;
    @Column(precision = 9, scale = 6) BigDecimal latitude;
    @Column(precision = 9, scale = 6) BigDecimal longitude;
    @Column(name = "created_at", nullable = false) Instant creeLe;
    @Column(name = "updated_at", nullable = false) Instant modifieLe;
    @Version @Column(nullable = false) long version;
}
