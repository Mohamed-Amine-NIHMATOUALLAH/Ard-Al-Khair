package ma.ardalkhair.notification.entities;

import jakarta.persistence.*;
import ma.ardalkhair.notification.enums.StatutRappel;

import java.time.Instant;
import java.util.UUID;

/** Rappel persistant lié à une intervention planifiée (RN-NOT-020 à 022). */
@Entity
@Table(name = "rappel",
    indexes = {
        @Index(name = "idx_rappel_planificateur", columnList = "statut, declencher_a"),
        @Index(name = "idx_rappel_intervention",  columnList = "intervention_id")
    })
public class RappelEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(name = "notification_id", nullable = false, columnDefinition = "uuid")
    private UUID notificationId;

    @Column(name = "destinataire_id", nullable = false, columnDefinition = "uuid")
    private UUID destinataireId;

    @Column(name = "intervention_id", nullable = false, columnDefinition = "uuid")
    private UUID interventionId;

    @Column(name = "declencher_a", nullable = false)
    private Instant declencherA;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 16)
    private StatutRappel statut = StatutRappel.PENDING;

    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected RappelEntity() {}

    public static RappelEntity planifier(UUID notificationId, UUID destinataireId,
                                          UUID interventionId, Instant declencherA,
                                          Instant maintenant) {
        var e = new RappelEntity();
        e.id = UUID.randomUUID();
        e.notificationId = notificationId;
        e.destinataireId = destinataireId;
        e.interventionId = interventionId;
        e.declencherA = declencherA;
        e.statut = StatutRappel.PENDING;
        e.creeLe = maintenant;
        return e;
    }

    public boolean peutEtreDeclenche(Instant maintenant) {
        return statut == StatutRappel.PENDING && !declencherA.isAfter(maintenant);
    }

    // Getters et setters de statut (pour le scheduler)
    public UUID getId() { return id; }
    public UUID getNotificationId() { return notificationId; }
    public UUID getDestinataire() { return destinataireId; }
    public UUID getInterventionId() { return interventionId; }
    public Instant getDeclencherA() { return declencherA; }
    public StatutRappel getStatut() { return statut; }
    public void setStatut(StatutRappel statut) { this.statut = statut; }
    public Instant getCreeLe() { return creeLe; }
    public long getVersion() { return version; }
}
