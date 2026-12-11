package ma.ardalkhair.access.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;

@Entity
@Table(name = "access_outbox_operation")
public class OutboxOperationEntity {
    @Id
    public UUID id;
    @Column(name = "operation_type", nullable = false, length = 64)
    public String operationType;
    @Column(name = "account_id")
    public UUID accountId;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 160)
    public String idempotencyKey;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public Status status;
    @Column(nullable = false)
    public int attempts;
    @Column(name = "next_attempt_at", nullable = false)
    public Instant nextAttemptAt;
    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt;
    @Column(name = "last_error", length = 512)
    public String lastError;
    @Column(name = "correlation_id", nullable = false)
    public UUID correlationId;
    @Version
    public long version;

    public enum Status { PENDING, PROCESSING, COMPLETED, DEAD }

    protected OutboxOperationEntity() {}

    public static OutboxOperationEntity pending(String type, UUID account, String key,
                                                 UUID correlation, Instant now) {
        var e = new OutboxOperationEntity();
        e.id = UUID.randomUUID();
        e.operationType = type;
        e.accountId = account;
        e.idempotencyKey = key;
        e.correlationId = correlation;
        e.status = Status.PENDING;
        e.nextAttemptAt = now;
        e.createdAt = now;
        e.updatedAt = now;
        return e;
    }
}
