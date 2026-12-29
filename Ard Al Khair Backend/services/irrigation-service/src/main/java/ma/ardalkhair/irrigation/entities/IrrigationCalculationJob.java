package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;

@Entity
@Table(name = "irrigation_calculation_job")
public class IrrigationCalculationJob {
    @Id
    private UUID id;
    @Column(name = "owner_subject", nullable = false, length = 255)
    private String ownerSubject;
    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;
    @Column(name = "farm_id", nullable = false, length = 128)
    private String farmId;
    @Column(name = "crop_id", nullable = false, length = 128)
    private String cropId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private CalculationOperation operation;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CalculationStatus status;
    @Enumerated(EnumType.STRING)
    @Column(name = "scientific_outcome", length = 24)
    private ScientificOutcome scientificOutcome;
    @Column(name = "correlation_id", nullable = false, length = 128)
    private String correlationId;
    @Column(name = "request_payload", nullable = false, columnDefinition = "text")
    private String requestPayload;
    @Column(name = "result_message_id", length = 128)
    private String resultMessageId;
    @Column(name = "error_code", length = 80)
    private String errorCode;
    @Column(name = "error_detail", length = 500)
    private String errorDetail;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "completed_at")
    private Instant completedAt;
    @Column(name = "review_email", length = 254)
    private String reviewEmail;
    @Column(name = "human_decision", length = 16)
    private String humanDecision;
    @Column(name = "human_note", length = 2000)
    private String humanNote;
    @Column(name = "reviewed_by", length = 255)
    private String reviewedBy;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected IrrigationCalculationJob() { }

    public IrrigationCalculationJob(UUID id, String ownerSubject, UUID parcelId, String farmId, String cropId,
            CalculationOperation operation, String correlationId, String requestPayload, Instant createdAt,
            Instant expiresAt) {
        this.id = id;
        this.ownerSubject = ownerSubject;
        this.parcelId = parcelId;
        this.farmId = farmId;
        this.cropId = cropId;
        this.operation = operation;
        this.correlationId = correlationId;
        this.requestPayload = requestPayload;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.status = CalculationStatus.QUEUED;
    }

    public void markPublished() {
        if (status == CalculationStatus.QUEUED) status = CalculationStatus.PUBLISHED;
    }

    public void complete(String resultMessageId, ScientificOutcome outcome, Instant at) {
        if (status == CalculationStatus.COMPLETED) return;
        status = CalculationStatus.COMPLETED;
        this.resultMessageId = resultMessageId;
        scientificOutcome = outcome;
        completedAt = at;
        errorCode = null;
        errorDetail = null;
    }

    public void fail(String code, String detail, Instant at) {
        if (status == CalculationStatus.COMPLETED || status == CalculationStatus.EXPIRED) return;
        status = CalculationStatus.FAILED;
        errorCode = code;
        errorDetail = detail;
        completedAt = at;
    }

    public void expire(Instant at) {
        if (status == CalculationStatus.QUEUED || status == CalculationStatus.PUBLISHED) {
            status = CalculationStatus.EXPIRED;
            errorCode = "request_expired";
            errorDetail = "The calculation did not complete before its expiry.";
            completedAt = at;
        }
    }

    public UUID getId() { return id; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public String getFarmId() { return farmId; }
    public String getCropId() { return cropId; }
    public CalculationOperation getOperation() { return operation; }
    public CalculationStatus getStatus() { return status; }
    public ScientificOutcome getScientificOutcome() { return scientificOutcome; }
    public String getCorrelationId() { return correlationId; }
    public String getRequestPayload() { return requestPayload; }
    public String getResultMessageId() { return resultMessageId; }
    public String getErrorCode() { return errorCode; }
    public String getErrorDetail() { return errorDetail; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCompletedAt() { return completedAt; }
    public long getVersion() { return version; }
    public String getReviewEmail() { return reviewEmail; }
    public String getHumanDecision() { return humanDecision; }
    public String getHumanNote() { return humanNote; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public void referTo(String email) { reviewEmail = email; }
    public void review(String reviewer, boolean confirmed, String note, Instant at) {
        humanDecision = confirmed ? "CONFIRMED" : "REJECTED";
        humanNote = note;
        reviewedBy = reviewer;
        reviewedAt = at;
    }
}
