package ma.ardalkhair.parcel.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "regional_soil_moisture_history")
public class RegionalSoilMoistureEntity {
    @Id
    private UUID id;

    @Column(name = "cell_id", nullable = false, length = 64)
    private String cellId;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "observation_date", nullable = false)
    private Instant observationDate;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "soil_moisture_rootzone_m3_m3", nullable = false, precision = 5, scale = 3)
    private BigDecimal rootzoneMoisture;

    @Column(name = "soil_moisture_surface_m3_m3", precision = 5, scale = 3)
    private BigDecimal surfaceMoisture;

    @Column(nullable = false, length = 16)
    private String unit;

    @Column(nullable = false, length = 128)
    private String source;

    @Column(name = "measurement_scope", nullable = false, length = 16)
    private String measurementScope;

    @Column(nullable = false, length = 16)
    private String quality;

    @Column(nullable = false)
    private String provenance;

    @Column(name = "granule_id", length = 128)
    private String granuleId;

    @Column(name = "granule_ids", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String granuleIdsJson;

    @Column(name = "spatial_resolution_m", nullable = false)
    private BigDecimal spatialResolutionM;

    @Column(nullable = false)
    private boolean synthetic;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RegionalSoilMoistureEntity() {}

    public UUID getId() { return id; }
    public String getCellId() { return cellId; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public Instant getObservationDate() { return observationDate; }
    public Instant getAvailableAt() { return availableAt; }
    public BigDecimal getRootzoneMoisture() { return rootzoneMoisture; }
    public BigDecimal getSurfaceMoisture() { return surfaceMoisture; }
    public String getUnit() { return unit; }
    public String getSource() { return source; }
    public String getMeasurementScope() { return measurementScope; }
    public String getQuality() { return quality; }
    public String getProvenance() { return provenance; }
    public String getGranuleId() { return granuleId; }
    public String getGranuleIdsJson() { return granuleIdsJson; }
    public BigDecimal getSpatialResolutionM() { return spatialResolutionM; }
    public boolean isSynthetic() { return synthetic; }
    public Instant getCreatedAt() { return createdAt; }
}
