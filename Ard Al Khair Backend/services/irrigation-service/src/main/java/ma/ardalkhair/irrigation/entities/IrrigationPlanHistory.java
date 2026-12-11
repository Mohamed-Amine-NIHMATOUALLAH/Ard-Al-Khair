package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "irrigation_plan_history")
public class IrrigationPlanHistory {
    @Id
    private UUID id;
    @Column(name = "plan_id", nullable = false)
    private UUID planId;
    @Column(name = "owner_subject", nullable = false, length = 255)
    private String ownerSubject;
    @Column(name = "previous_status", length = 24)
    private String previousStatus;
    @Column(name = "new_status", nullable = false, length = 24)
    private String newStatus;
    @Column(name = "changed_by", nullable = false, length = 255)
    private String changedBy;
    @Column(length = 500)
    private String reason;
    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected IrrigationPlanHistory() { }

    public IrrigationPlanHistory(UUID id, UUID planId, String ownerSubject, String previousStatus,
            String newStatus, String changedBy, String reason, Instant changedAt) {
        this.id = id;
        this.planId = planId;
        this.ownerSubject = ownerSubject;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = changedAt;
    }
}
