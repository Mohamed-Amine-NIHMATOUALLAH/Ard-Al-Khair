package ma.ardalkhair.parcel.entities;

import jakarta.persistence.*;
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
