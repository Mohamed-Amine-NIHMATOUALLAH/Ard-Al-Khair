package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "irrigation_outbox_event")
public class OutboxEvent {
    @Id
    private UUID id;
    @Column(name = "calculation_job_id", nullable = false, unique = true)
    private UUID calculationJobId;
    @Column(name = "routing_key", nullable = false, length = 160)
    private String routingKey;
    @Column(name = "payload_json", nullable = false, columnDefinition = "text")
    private String payloadJson;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "available_at", nullable = false)
    private Instant availableAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "failed_at")
    private Instant failedAt;
    @Column(name = "last_error", length = 500)
    private String lastError;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected OutboxEvent() { }

    public OutboxEvent(UUID id, UUID calculationJobId, String routingKey, String payloadJson,
            Instant createdAt) {
        this.id = id;
        this.calculationJobId = calculationJobId;
        this.routingKey = routingKey;
        this.payloadJson = payloadJson;
        this.createdAt = createdAt;
        availableAt = createdAt;
    }

    public void markPublished(Instant at) { publishedAt = at; }
    public void markFailed(Instant at) { failedAt = at; }

    public void recordFailure(String reason, Instant retryAt) {
        attempts++;
        lastError = reason;
        availableAt = retryAt;
    }

    public UUID getId() { return id; }
    public UUID getCalculationJobId() { return calculationJobId; }
    public String getRoutingKey() { return routingKey; }
    public String getPayloadJson() { return payloadJson; }
    public int getAttempts() { return attempts; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getFailedAt() { return failedAt; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
