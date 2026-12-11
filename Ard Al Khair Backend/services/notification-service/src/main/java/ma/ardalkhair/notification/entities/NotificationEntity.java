package ma.ardalkhair.notification.entities;

import jakarta.persistence.*;
import ma.ardalkhair.notification.enums.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Entité JPA principale. Adapte les attributs UML (id:Long → UUID, titre/message → clés i18n).
 * Pas de clé étrangère vers d'autres bases microservices.
 */
@Entity
@Table(name = "notification",
    indexes = {
        @Index(name = "idx_notification_dest_statut",   columnList = "destinataire_id, statut"),
        @Index(name = "idx_notification_dest_creation", columnList = "destinataire_id, date_creation DESC")
    })
public class NotificationEntity {

    @Id
    @Column(columnDefinition = "uuid")
    private UUID id;

    @Column(name = "destinataire_id", nullable = false, columnDefinition = "uuid")
    private UUID destinataireId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_notification", nullable = false, length = 24)
    private TypeNotification typeNotification;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", nullable = false, length = 16)
    private Priorite priorite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 16)
    private StatutNotification statut = StatutNotification.NON_LUE;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", nullable = false, length = 16)
    private CanalNotification canal = CanalNotification.APPLICATION;

    /** Clé de traduction du titre (RN-NOT-026). Jamais de texte libre. */
    @Column(name = "titre_key", nullable = false, length = 120)
    private String titreKey;

    /** Clé de traduction du message. */
    @Column(name = "message_key", nullable = false, length = 120)
    private String messageKey;

    /** Paramètres JSON de substitution (nom parcelle, score…). */
    @Column(name = "parametres_json", columnDefinition = "jsonb")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
    private String parametresJson;

    /** UUID de l'événement source — clé de déduplication. */
    @Column(name = "source_evenement_id", nullable = false, columnDefinition = "uuid")
    private UUID sourceEvenementId;

    @Column(name = "source_service", nullable = false, length = 64)
    private String sourceService;

    /** Référence optionnelle à la ressource métier (analyseId, interventionId…). */
    @Column(name = "reference_objet", length = 80)
    private String referenceObjet;

    @Column(name = "date_creation", nullable = false)
    private Instant dateCreation;

    @Column(name = "date_lecture")
    private Instant dateLecture;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected NotificationEntity() {}

    // --- Factory method ---

    public static NotificationEntity creer(UUID destinataireId, TypeNotification type,
                                            Priorite priorite, String titreKey, String messageKey,
                                            String parametresJson, UUID sourceEvenementId,
                                            String sourceService, String referenceObjet,
                                            Instant maintenant) {
        var e = new NotificationEntity();
        e.id = UUID.randomUUID();
        e.destinataireId = destinataireId;
        e.typeNotification = type;
        e.priorite = priorite;
        e.statut = StatutNotification.NON_LUE;
        e.canal = CanalNotification.APPLICATION;
        e.titreKey = titreKey;
        e.messageKey = messageKey;
        e.parametresJson = parametresJson;
        e.sourceEvenementId = sourceEvenementId;
        e.sourceService = sourceService;
        e.referenceObjet = referenceObjet;
        e.dateCreation = maintenant;
        return e;
    }

    // --- Comportements métier ---

    /**
     * Marque comme lue. Idempotent si déjà LUE (RN-NOT-011, RN-NOT-012).
     */
    public void marquerCommeLue(Instant maintenant) {
        if (this.statut == StatutNotification.LUE) return;
        this.statut = StatutNotification.LUE;
        this.dateLecture = maintenant;
    }

    public boolean appartientA(UUID sujetId) {
        return this.destinataireId.equals(sujetId);
    }

    public boolean estNonLue() {
        return this.statut == StatutNotification.NON_LUE;
    }

    // --- Getters ---
    public UUID getId() { return id; }
    public UUID getDestinatairehId() { return destinataireId; }
    public UUID getDestinataire() { return destinataireId; }
    public TypeNotification getTypeNotification() { return typeNotification; }
    public Priorite getPriorite() { return priorite; }
    public StatutNotification getStatut() { return statut; }
    public CanalNotification getCanal() { return canal; }
    public String getTitreKey() { return titreKey; }
    public String getMessageKey() { return messageKey; }
    public String getParametresJson() { return parametresJson; }
    public UUID getSourceEvenementId() { return sourceEvenementId; }
    public String getSourceService() { return sourceService; }
    public String getReferenceObjet() { return referenceObjet; }
    public Instant getDateCreation() { return dateCreation; }
    public Instant getDateLecture() { return dateLecture; }
    public long getVersion() { return version; }
}
