package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ma.ardalkhair.irrigation.enums.RecalculationAttemptStatus;

@Entity
@Table(name = "irrigation_recalculation_history")
public class RecalculationHistory {
    @Id
    private UUID id;
    @Column(name = "owner_subject", nullable = false, length = 255)
    private String ownerSubject;
    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;
    @Column(name = "previous_recommendation_id")
    private UUID previousRecommendationId;
    @Column(name = "calculation_job_id")
    private UUID calculationJobId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private RecalculationAttemptStatus status;
    @Column(nullable = false, length = 500)
    private String reason;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RecalculationHistory() { }

    public RecalculationHistory(UUID id, String ownerSubject, UUID parcelId,
            UUID previousRecommendationId, UUID calculationJobId, RecalculationAttemptStatus status,
            String reason, Instant createdAt) {
        this.id = id;
        this.ownerSubject = ownerSubject;
        this.parcelId = parcelId;
        this.previousRecommendationId = previousRecommendationId;
        this.calculationJobId = calculationJobId;
        this.status = status;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public UUID getPreviousRecommendationId() { return previousRecommendationId; }
    public UUID getCalculationJobId() { return calculationJobId; }
    public RecalculationAttemptStatus getStatus() { return status; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
}
