package ma.ardalkhair.notification.entities;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Transactional Inbox pour déduplication at-least-once RabbitMQ (RN-NOT-018). */
@Entity
@Table(name = "inbox_evenement",
    indexes = { @Index(name = "idx_inbox_cle", columnList = "cle_idempotence") })
public class InboxEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(name = "cle_idempotence", nullable = false, unique = true, length = 220)
    private String cleIdempotence;

    @Column(name = "service_producteur", nullable = false, length = 64)
    private String serviceProducteur;

    @Column(name = "type_evenement", nullable = false, length = 64)
    private String typeEvenement;

    @Column(name = "reference_objet", length = 80)
    private String referenceObjet;

    @Column(name = "statut", nullable = false, length = 20)
    private String statut;

    @Column(name = "tentatives", nullable = false)
    private int tentatives;

    @Column(name = "correlation_id", nullable = false, columnDefinition = "uuid")
    private UUID correlationId;

    @Column(name = "cree_a", nullable = false)
    private Instant creeA;

    @Column(name = "mis_a_jour_a", nullable = false)
    private Instant misAJourA;

    @Column(name = "derniere_erreur", length = 512)
    private String derniereErreur;

    protected InboxEntity() {}

    public static InboxEntity creer(String cleIdempotence, String serviceProducteur,
                                     String typeEvenement, String referenceObjet,
                                     UUID correlationId, Instant maintenant) {
        var e = new InboxEntity();
        e.id = UUID.randomUUID();
        e.cleIdempotence = cleIdempotence;
        e.serviceProducteur = serviceProducteur;
        e.typeEvenement = typeEvenement;
        e.referenceObjet = referenceObjet;
        e.statut = "EN_TRAITEMENT";
        e.tentatives = 0;
        e.correlationId = correlationId;
        e.creeA = maintenant;
        e.misAJourA = maintenant;
        return e;
    }

    public void marquerTraite(Instant maintenant) {
        this.statut = "TRAITE";
        this.misAJourA = maintenant;
    }

    public void marquerEchec(String erreur, int tentatives, Instant maintenant) {
        this.statut = "ECHEC";
        this.tentatives = tentatives;
        this.derniereErreur = erreur != null && erreur.length() > 512 ? erreur.substring(0, 512) : erreur;
        this.misAJourA = maintenant;
    }

    public String getCleIdempotence() { return cleIdempotence; }
    public String getStatut() { return statut; }
    public String getServiceProducteur() { return serviceProducteur; }
    public String getTypeEvenement() { return typeEvenement; }
    public int getTentatives() { return tentatives; }
}
