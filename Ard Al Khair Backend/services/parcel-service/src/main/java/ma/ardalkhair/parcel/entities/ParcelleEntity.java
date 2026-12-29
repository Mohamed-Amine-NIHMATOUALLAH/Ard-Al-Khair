package ma.ardalkhair.parcel.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parcel")
@Access(AccessType.FIELD)
public class ParcelleEntity {

    @Id
    private UUID id;

    @Column(name = "owner_subject", nullable = false, length = 255)
    private String proprietaire;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "area_hectares", nullable = false, precision = 12, scale = 4)
    private BigDecimal superficie;

    @Column(name = "location_name", nullable = false, length = 160)
    private String localisation;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "created_at", nullable = false)
    private Instant creeLe;

    @Column(name = "updated_at", nullable = false)
    private Instant modifieLe;

    @Version
    @Column(nullable = false)
    private long version;

    // --- Caractéristiques agronomiques (TimesFM) ---
    @Column(name = "crop_type", length = 64)
    private String cropType;

    @Column(name = "growth_stage", length = 32)
    private String growthStage;

    @Column(name = "soil_type", length = 32)
    private String soilType;

    @Column(name = "field_capacity_m3_m3", precision = 5, scale = 3)
    private BigDecimal fieldCapacityM3M3;

    @Column(name = "permanent_wilting_point_m3_m3", precision = 5, scale = 3)
    private BigDecimal permanentWiltingPointM3M3;

    @Column(name = "root_depth_m", precision = 4, scale = 2)
    private BigDecimal rootDepthM;

    @Column(name = "depletion_fraction", precision = 3, scale = 2)
    private BigDecimal depletionFraction;

    @Column(name = "crop_coefficient", precision = 3, scale = 2)
    private BigDecimal cropCoefficient;

    @Column(name = "irrigation_method", length = 32)
    private String irrigationMethod;

    @Column(name = "irrigation_efficiency", precision = 3, scale = 2)
    private BigDecimal irrigationEfficiency;

    @Column(name = "flow_rate_m3_h", precision = 8, scale = 2)
    private BigDecimal flowRateM3H;

    @Column(name = "irrigation_constraints", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String irrigationConstraintsJson;

    @Column(name = "agronomic_data_complete", nullable = false)
    private boolean agronomicDataComplete = false;

    @Column(name = "agronomic_data_updated_at")
    private Instant agronomicDataUpdatedAt;

    /** Constructeur JPA requis. */
    protected ParcelleEntity() {}

    // --- Getters ---
    public UUID getId() { return id; }
    public String getProprietaire() { return proprietaire; }
    public String getName() { return name; }
    public BigDecimal getSuperficie() { return superficie; }
    public String getLocalisation() { return localisation; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getModifieLe() { return modifieLe; }
    public long getVersion() { return version; }

    // Getters agronomiques
    public String getCropType() { return cropType; }
    public String getGrowthStage() { return growthStage; }
    public String getSoilType() { return soilType; }
    public BigDecimal getFieldCapacityM3M3() { return fieldCapacityM3M3; }
    public BigDecimal getPermanentWiltingPointM3M3() { return permanentWiltingPointM3M3; }
    public BigDecimal getRootDepthM() { return rootDepthM; }
    public BigDecimal getDepletionFraction() { return depletionFraction; }
    public BigDecimal getCropCoefficient() { return cropCoefficient; }
    public String getIrrigationMethod() { return irrigationMethod; }
    public BigDecimal getIrrigationEfficiency() { return irrigationEfficiency; }
    public BigDecimal getFlowRateM3H() { return flowRateM3H; }
    public String getIrrigationConstraintsJson() { return irrigationConstraintsJson; }
    public boolean isAgronomicDataComplete() { return agronomicDataComplete; }
    public Instant getAgronomicDataUpdatedAt() { return agronomicDataUpdatedAt; }

    // --- Setters (package-private pour le service) ---
    void setId(UUID id) { this.id = id; }
    void setProprietaire(String proprietaire) { this.proprietaire = proprietaire; }
    void setName(String name) { this.name = name; }
    void setSuperficie(BigDecimal superficie) { this.superficie = superficie; }
    void setLocalisation(String localisation) { this.localisation = localisation; }
    void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    void setCreeLe(Instant creeLe) { this.creeLe = creeLe; }
    void setModifieLe(Instant modifieLe) { this.modifieLe = modifieLe; }

    // Setters agronomiques
    void setCropType(String cropType) { this.cropType = cropType; }
    void setGrowthStage(String growthStage) { this.growthStage = growthStage; }
    void setSoilType(String soilType) { this.soilType = soilType; }
    void setFieldCapacityM3M3(BigDecimal fieldCapacityM3M3) { this.fieldCapacityM3M3 = fieldCapacityM3M3; }
    void setPermanentWiltingPointM3M3(BigDecimal permanentWiltingPointM3M3) { this.permanentWiltingPointM3M3 = permanentWiltingPointM3M3; }
    void setRootDepthM(BigDecimal rootDepthM) { this.rootDepthM = rootDepthM; }
    void setDepletionFraction(BigDecimal depletionFraction) { this.depletionFraction = depletionFraction; }
    void setCropCoefficient(BigDecimal cropCoefficient) { this.cropCoefficient = cropCoefficient; }
    void setIrrigationMethod(String irrigationMethod) { this.irrigationMethod = irrigationMethod; }
    void setIrrigationEfficiency(BigDecimal irrigationEfficiency) { this.irrigationEfficiency = irrigationEfficiency; }
    void setFlowRateM3H(BigDecimal flowRateM3H) { this.flowRateM3H = flowRateM3H; }
    void setIrrigationConstraintsJson(String irrigationConstraintsJson) { this.irrigationConstraintsJson = irrigationConstraintsJson; }
    void setAgronomicDataComplete(boolean agronomicDataComplete) { this.agronomicDataComplete = agronomicDataComplete; }
    void setAgronomicDataUpdatedAt(Instant agronomicDataUpdatedAt) { this.agronomicDataUpdatedAt = agronomicDataUpdatedAt; }

    // --- Factory method (avec validation des invariants) ---
    public static ParcelleEntity creer(UUID id, String proprietaire, String nom, BigDecimal superficie,
                                 String localisation, BigDecimal latitude, BigDecimal longitude,
                                 Instant maintenant) {
        validerCoordonnees(latitude, longitude);
        var e = new ParcelleEntity();
        e.id = id;
        e.proprietaire = proprietaire;
        e.name = nom;
        e.superficie = superficie;
        e.localisation = localisation;
        e.latitude = latitude;
        e.longitude = longitude;
        e.creeLe = maintenant;
        e.modifieLe = maintenant;
        return e;
    }

    // --- Méthode métier ---
    public void modifier(String nom, BigDecimal superficie, String localisation,
                   BigDecimal latitude, BigDecimal longitude, Instant maintenant) {
        validerCoordonnees(latitude, longitude);
        this.name = nom;
        this.superficie = superficie;
        this.localisation = localisation;
        this.latitude = latitude;
        this.longitude = longitude;
        this.modifieLe = maintenant;
    }

    /**
     * Met à jour les caractéristiques agronomiques de la parcelle.
     * Valide que toutes les données critiques sont renseignées avant de marquer comme complete.
     */
    public void modifierCaracteristiquesAgronomiques(
        String cropType,
        String growthStage,
        String soilType,
        BigDecimal fieldCapacityM3M3,
        BigDecimal permanentWiltingPointM3M3,
        BigDecimal rootDepthM,
        BigDecimal depletionFraction,
        BigDecimal cropCoefficient,
        String irrigationMethod,
        BigDecimal irrigationEfficiency,
        BigDecimal flowRateM3H,
        String irrigationConstraintsJson,
        Instant maintenant
    ) {
        // Validation: point de flétrissement < capacité au champ
        if (permanentWiltingPointM3M3 != null && fieldCapacityM3M3 != null) {
            if (permanentWiltingPointM3M3.compareTo(fieldCapacityM3M3) >= 0) {
                throw new IllegalArgumentException(
                    "Le point de flétrissement permanent doit être inférieur à la capacité au champ"
                );
            }
        }

        this.cropType = cropType;
        this.growthStage = growthStage;
        this.soilType = soilType;
        this.fieldCapacityM3M3 = fieldCapacityM3M3;
        this.permanentWiltingPointM3M3 = permanentWiltingPointM3M3;
        this.rootDepthM = rootDepthM;
        this.depletionFraction = depletionFraction;
        this.cropCoefficient = cropCoefficient;
        this.irrigationMethod = irrigationMethod;
        this.irrigationEfficiency = irrigationEfficiency;
        this.flowRateM3H = flowRateM3H;
        this.irrigationConstraintsJson = irrigationConstraintsJson;
        this.agronomicDataUpdatedAt = maintenant;
        this.modifieLe = maintenant;

        // Vérifier si toutes les données critiques sont renseignées
        this.agronomicDataComplete = estComplet();
    }

    /**
     * Vérifie si toutes les données agronomiques critiques sont renseignées.
     */
    private boolean estComplet() {
        return cropType != null
            && soilType != null
            && fieldCapacityM3M3 != null
            && permanentWiltingPointM3M3 != null
            && rootDepthM != null
            && depletionFraction != null
            && cropCoefficient != null
            && irrigationMethod != null
            && irrigationEfficiency != null;
    }

    // --- Validation des invariants ---
    private static void validerCoordonnees(BigDecimal latitude, BigDecimal longitude) {
        // Les deux coordonnées doivent être fournies ensemble ou absentes toutes les deux
        if ((latitude == null) != (longitude == null)) {
            throw new IllegalArgumentException("Latitude et longitude doivent être fournies ensemble.");
        }
        if (latitude != null) {
            if (latitude.compareTo(new BigDecimal("-90")) < 0 || latitude.compareTo(new BigDecimal("90")) > 0) {
                throw new IllegalArgumentException("Latitude hors bornes.");
            }
        }
        if (longitude != null) {
            if (longitude.compareTo(new BigDecimal("-180")) < 0 || longitude.compareTo(new BigDecimal("180")) > 0) {
                throw new IllegalArgumentException("Longitude hors bornes.");
            }
        }
    }
}
