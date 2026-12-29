package ma.ardalkhair.sensor.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "sensor_device")
public class CapteurEntity {
    @Id UUID id;
    @Column(name = "owner_subject", nullable = false) String proprietaire;
    @Column(name = "parcel_id") UUID parcelleId;
    @Column(nullable = false, length = 120) String name;
    @Column(name = "sensor_type", nullable = false, length = 40) String type;
    @Column(name = "unit", nullable = false, length = 20) String unite;
    @Column(nullable = false) boolean active;
    @Column(name = "created_at", nullable = false) Instant creeLe;
    @Column(name = "updated_at", nullable = false) Instant modifieLe;
    @Version @Column(nullable = false) long version;

    protected CapteurEntity() { /* JPA */ }

    private CapteurEntity(UUID id, String proprietaire, UUID parcelleId, String nom, String type, String unite,
                          boolean actif, Instant creeLe, Instant modifieLe) {
        valider(proprietaire, parcelleId, nom, type, unite, creeLe, modifieLe);
        this.id = id; this.proprietaire = proprietaire; this.parcelleId = parcelleId;
        this.name = nom; this.type = type; this.unite = unite; this.active = actif;
        this.creeLe = creeLe; this.modifieLe = modifieLe;
    }

    /** Factory métier : crée un capteur actif, horodaté à l'instant donné. */
    public static CapteurEntity creer(UUID id, String proprietaire, UUID parcelleId, String nom, String type,
                                       String unite, Instant maintenant) {
        if (id == null || parcelleId == null || maintenant == null) throw new IllegalArgumentException("Données de capteur invalides.");
        return new CapteurEntity(id, proprietaire, parcelleId, nom, type, unite, true, maintenant, maintenant);
    }

    /** Applique une modification en conservant parcelleId et l'horodatage de création. */
    public CapteurEntity modifier(String nom, String type, String unite, boolean actif, Instant maintenant) {
        if (maintenant == null) throw new IllegalArgumentException("Horodatage manquant.");
        valider(proprietaire, parcelleId, nom, type, unite, creeLe, maintenant);
        this.name = nom; this.type = type; this.unite = unite; this.active = actif; this.modifieLe = maintenant;
        return this;
    }

    public CapteurEntity associer(UUID nouvelleParcelle, Instant maintenant) {
        if (maintenant == null) throw new IllegalArgumentException("Horodatage manquant.");
        this.parcelleId = nouvelleParcelle;
        this.modifieLe = maintenant;
        return this;
    }

    private static void valider(String proprietaire, UUID parcelleId, String nom, String type, String unite,
                                Instant creeLe, Instant modifieLe) {
        if (proprietaire == null || proprietaire.isBlank()
                || nom == null || nom.isBlank() || type == null || type.isBlank()
                || unite == null || unite.isBlank() || creeLe == null || modifieLe == null) {
            throw new IllegalArgumentException("Données de capteur invalides.");
        }
    }

    public UUID getId() { return id; }
    public String getProprietaire() { return proprietaire; }
    public UUID getParcelleId() { return parcelleId; }
    public String getNom() { return name; }
    public String getType() { return type; }
    public String getUnite() { return unite; }
    public boolean isActif() { return active; }
    public Instant getCreeLe() { return creeLe; }
    public Instant getModifieLe() { return modifieLe; }
    public long getVersion() { return version; }
}
