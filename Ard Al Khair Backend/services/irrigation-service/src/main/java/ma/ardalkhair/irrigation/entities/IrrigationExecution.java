package ma.ardalkhair.irrigation.entities;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "irrigation_execution")
public class IrrigationExecution {
    @Id
    private UUID id;
    @Column(name = "owner_subject", nullable = false, length = 255)
    private String ownerSubject;
    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id")
    private IrrigationPlan plan;
    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;
    @Column(name = "net_dose_mm", nullable = false, precision = 12, scale = 4)
    private BigDecimal netDoseMm;
    @Column(name = "gross_dose_mm", nullable = false, precision = 12, scale = 4)
    private BigDecimal grossDoseMm;
    @Column(name = "volume_m3", nullable = false, precision = 16, scale = 4)
    private BigDecimal volumeM3;
    @Column(name = "duration_minutes", nullable = false, precision = 12, scale = 2)
    private BigDecimal durationMinutes;
    @Column(name = "method", nullable = false, length = 80)
    private String method;
    @Column(length = 1000)
    private String notes;
    @Column(name = "recorded_by", nullable = false, length = 255)
    private String recordedBy;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IrrigationExecution() { }

    public IrrigationExecution(UUID id, String ownerSubject, UUID parcelId, IrrigationPlan plan,
            Instant executedAt, BigDecimal netDoseMm, BigDecimal grossDoseMm, BigDecimal volumeM3,
            BigDecimal durationMinutes, String method, String notes, Instant createdAt) {
        this.id = id;
        this.ownerSubject = ownerSubject;
        this.parcelId = parcelId;
        this.plan = plan;
        this.executedAt = executedAt;
        this.netDoseMm = netDoseMm;
        this.grossDoseMm = grossDoseMm;
        this.volumeM3 = volumeM3;
        this.durationMinutes = durationMinutes;
        this.method = method;
        this.notes = notes;
        recordedBy = ownerSubject;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public IrrigationPlan getPlan() { return plan; }
    public Instant getExecutedAt() { return executedAt; }
    public BigDecimal getNetDoseMm() { return netDoseMm; }
    public BigDecimal getGrossDoseMm() { return grossDoseMm; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public BigDecimal getDurationMinutes() { return durationMinutes; }
    public String getMethod() { return method; }
    public String getNotes() { return notes; }
    public String getRecordedBy() { return recordedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
