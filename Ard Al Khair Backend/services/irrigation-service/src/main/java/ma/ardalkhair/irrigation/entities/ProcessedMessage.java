package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "irrigation_processed_message")
public class ProcessedMessage {
    @Id
    @Column(name = "idempotency_key", length = 160)
    private String idempotencyKey;
    @Column(name = "message_id", length = 128)
    private String messageId;
    @Column(name = "correlation_id", length = 128)
    private String correlationId;
    @Column(name = "payload_sha256", nullable = false, length = 64)
    private String payloadSha256;
    @Column(nullable = false, length = 32)
    private String disposition;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected ProcessedMessage() { }

    public ProcessedMessage(String idempotencyKey, String messageId, String correlationId,
            String payloadSha256, String disposition, Instant receivedAt) {
        this.idempotencyKey = idempotencyKey;
        this.messageId = messageId;
        this.correlationId = correlationId;
        this.payloadSha256 = payloadSha256;
        this.disposition = disposition;
        this.receivedAt = receivedAt;
    }

    public String getPayloadSha256() { return payloadSha256; }
}
