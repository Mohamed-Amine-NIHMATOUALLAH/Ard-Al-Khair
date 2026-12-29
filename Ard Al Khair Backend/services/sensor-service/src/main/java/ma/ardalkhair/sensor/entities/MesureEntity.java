package ma.ardalkhair.sensor.entities;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sensor_measurement")
public class MesureEntity {
    @Id UUID id;
    @Column(name = "sensor_id", nullable = false) UUID capteurId;
    @Column(name = "value", nullable = false, precision = 16, scale = 6) BigDecimal valeur;
    @Column(name = "measured_at", nullable = false) Instant mesureeLe;
    @Column(name = "created_at", nullable = false) Instant creeeLe;

    protected MesureEntity() { /* JPA */ }

    /** Factory métier : crée une mesure valide. */
    public static MesureEntity creer(UUID id, UUID capteurId, BigDecimal valeur, Instant mesureeLe, Instant maintenant) {
        if (id == null || capteurId == null || valeur == null || mesureeLe == null || maintenant == null) {
            throw new IllegalArgumentException("Données de mesure invalides.");
        }
        MesureEntity e = new MesureEntity();
        e.id = id; e.capteurId = capteurId; e.valeur = valeur; e.mesureeLe = mesureeLe; e.creeeLe = maintenant;
        return e;
    }

    public UUID getId() { return id; }
    public UUID getCapteurId() { return capteurId; }
    public BigDecimal getValeur() { return valeur; }
    public Instant getMesureeLe() { return mesureeLe; }
    public Instant getCreeeLe() { return creeeLe; }
}
