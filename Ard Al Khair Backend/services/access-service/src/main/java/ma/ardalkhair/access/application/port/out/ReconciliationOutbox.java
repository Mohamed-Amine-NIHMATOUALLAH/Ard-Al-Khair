package ma.ardalkhair.access.application.port.out;

import java.time.Instant;
import java.util.UUID;

public interface ReconciliationOutbox {
    UUID enqueue(String operationType, UUID accountId, String idempotencyKey, UUID correlationId, Instant now);
}
