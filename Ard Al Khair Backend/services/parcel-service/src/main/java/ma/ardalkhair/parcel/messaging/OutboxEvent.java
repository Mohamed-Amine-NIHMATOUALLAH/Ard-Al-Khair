package ma.ardalkhair.parcel.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "parcel_outbox_event")
public class OutboxEvent {
    @Id private UUID id;
    @Column(name = "event_type", nullable = false, length = 120) private String eventType;
    @Column(name = "aggregate_id", nullable = false) private UUID aggregateId;
    @Column(name = "user_subject", nullable = false, length = 255) private String userSubject;
    @Column(name = "payload_json", nullable = false, columnDefinition = "text") private String payloadJson;
    @Column(nullable = false) private int attempts;
    @Column(name = "available_at", nullable = false) private Instant availableAt;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "failed_at") private Instant failedAt;
    @Column(name = "last_error", length = 500) private String lastError;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Version @Column(nullable = false) private long version;

    protected OutboxEvent() { }

    public OutboxEvent(UUID id, String eventType, UUID aggregateId, String userSubject,
                       String payloadJson, Instant createdAt) {
        this.id = id; this.eventType = eventType; this.aggregateId = aggregateId;
        this.userSubject = userSubject; this.payloadJson = payloadJson;
        this.createdAt = createdAt; this.availableAt = createdAt;
    }

    public void markPublished(Instant at) { publishedAt = at; }
    public void markFailed(Instant at) { failedAt = at; }
    public void recordFailure(String reason, Instant retryAt) {
        attempts++; lastError = reason; availableAt = retryAt;
    }
    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public UUID getAggregateId() { return aggregateId; }
    public String getUserSubject() { return userSubject; }
    public String getPayloadJson() { return payloadJson; }
    public int getAttempts() { return attempts; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getFailedAt() { return failedAt; }
    public String getLastError() { return lastError; }
    public Instant getCreatedAt() { return createdAt; }
}
