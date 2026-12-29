package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ma.ardalkhair.irrigation.enums.PlanStatus;

@Entity
@Table(name = "irrigation_plan")
public class IrrigationPlan {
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
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recommendation_id", nullable = false)
    private IrrigationRecommendation recommendation;
    @Column(name = "revises_plan_id")
    private UUID revisesPlanId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PlanStatus status;
    @Column(name = "proposal_json", nullable = false, columnDefinition = "text")
    private String proposalJson;
    @Column(name = "creation_reason", length = 500)
    private String creationReason;
    @Column(name = "scheduled_start")
    private Instant scheduledStart;
    @Column(name = "scheduled_end")
    private Instant scheduledEnd;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "confirmed_at")
    private Instant confirmedAt;
    @Column(name = "decided_by", length = 255)
    private String decidedBy;
    @Column(name = "decision_reason", length = 500)
    private String decisionReason;
    @Version
    @Column(nullable = false)
    private long version;

    protected IrrigationPlan() { }

    public IrrigationPlan(UUID id, IrrigationRecommendation recommendation, String proposalJson,
            UUID revisesPlanId, Instant scheduledStart, Instant scheduledEnd, String creationReason,
            Instant createdAt) {
        this.id = id;
        this.recommendation = recommendation;
        ownerSubject = recommendation.getOwnerSubject();
        parcelId = recommendation.getParcelId();
        farmId = recommendation.getFarmId();
        cropId = recommendation.getCropId();
        this.proposalJson = proposalJson;
        this.revisesPlanId = revisesPlanId;
        this.scheduledStart = scheduledStart;
        this.scheduledEnd = scheduledEnd;
        this.creationReason = creationReason;
        this.createdAt = createdAt;
        status = PlanStatus.PROPOSED;
    }

    public void confirm(String subject, Instant at) {
        requireProposed();
        status = PlanStatus.CONFIRMED;
        decidedBy = subject;
        confirmedAt = at;
    }

    public void reject(String subject, String reason) {
        requireProposed();
        status = PlanStatus.REJECTED;
        decidedBy = subject;
        decisionReason = reason;
    }

    public void cancel(String subject, String reason) {
        if (status != PlanStatus.PROPOSED && status != PlanStatus.CONFIRMED
                && status != PlanStatus.POSTPONED) {
            throw new IllegalStateException("Only an active plan can be cancelled.");
        }
        status = PlanStatus.CANCELLED;
        decidedBy = subject;
        decisionReason = reason;
    }

    public void reschedule(Instant start, Instant end) {
        requireReschedulable();
        scheduledStart = start;
        scheduledEnd = end;
    }

    public void postpone(Instant start, Instant end, String subject, String reason) {
        requireReschedulable();
        scheduledStart = start;
        scheduledEnd = end;
        status = PlanStatus.POSTPONED;
        decidedBy = subject;
        decisionReason = reason;
    }

    public void complete(String subject) {
        if (status != PlanStatus.CONFIRMED && status != PlanStatus.POSTPONED) {
            throw new IllegalStateException("Only a confirmed or postponed plan can be completed.");
        }
        status = PlanStatus.COMPLETED;
        decidedBy = subject;
        decisionReason = null;
    }

    public void supersede() {
        if (status == PlanStatus.CONFIRMED) status = PlanStatus.SUPERSEDED;
    }

    private void requireReschedulable() {
        if (status != PlanStatus.PROPOSED && status != PlanStatus.CONFIRMED
                && status != PlanStatus.POSTPONED) {
            throw new IllegalStateException("Only an active plan can be rescheduled.");
        }
    }

    private void requireProposed() {
        if (status != PlanStatus.PROPOSED) {
            throw new IllegalStateException("Only a proposed plan can be confirmed or rejected.");
        }
    }

    public UUID getId() { return id; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public String getFarmId() { return farmId; }
    public String getCropId() { return cropId; }
    public IrrigationRecommendation getRecommendation() { return recommendation; }
    public UUID getRevisesPlanId() { return revisesPlanId; }
    public PlanStatus getStatus() { return status; }
    public String getProposalJson() { return proposalJson; }
    public String getCreationReason() { return creationReason; }
    public Instant getScheduledStart() { return scheduledStart; }
    public Instant getScheduledEnd() { return scheduledEnd; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecisionReason() { return decisionReason; }
    public long getVersion() { return version; }
}
