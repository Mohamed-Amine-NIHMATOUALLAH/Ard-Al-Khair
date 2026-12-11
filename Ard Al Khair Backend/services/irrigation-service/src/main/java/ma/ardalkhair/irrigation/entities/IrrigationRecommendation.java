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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;

@Entity
@Table(name = "irrigation_recommendation")
public class IrrigationRecommendation {
    @Id
    private UUID id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "calculation_job_id", nullable = false, unique = true)
    private IrrigationCalculationJob calculationJob;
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
    @Column(nullable = false, length = 24)
    private ScientificOutcome outcome;
    @Column(name = "response_json", nullable = false, columnDefinition = "text")
    private String responseJson;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IrrigationRecommendation() { }

    public IrrigationRecommendation(UUID id, IrrigationCalculationJob job, String responseJson, Instant createdAt) {
        this.id = id;
        calculationJob = job;
        ownerSubject = job.getOwnerSubject();
        parcelId = job.getParcelId();
        farmId = job.getFarmId();
        cropId = job.getCropId();
        operation = job.getOperation();
        outcome = job.getScientificOutcome();
        this.responseJson = responseJson;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public IrrigationCalculationJob getCalculationJob() { return calculationJob; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public String getFarmId() { return farmId; }
    public String getCropId() { return cropId; }
    public CalculationOperation getOperation() { return operation; }
    public ScientificOutcome getOutcome() { return outcome; }
    public String getResponseJson() { return responseJson; }
    public Instant getCreatedAt() { return createdAt; }
}
