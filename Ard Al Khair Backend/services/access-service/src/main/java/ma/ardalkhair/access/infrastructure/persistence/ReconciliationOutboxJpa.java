package ma.ardalkhair.access.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.application.port.out.ReconciliationOutbox;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class ReconciliationOutboxJpa implements ReconciliationOutbox {
    private final OutboxOperationRepository repository;
    ReconciliationOutboxJpa(OutboxOperationRepository repository) { this.repository=repository; }
    @Override @Transactional
    public UUID enqueue(String type, UUID account, String key, UUID correlation, Instant now) {
        return repository.findByIdempotencyKey(key).map(e -> e.id)
                .orElseGet(() -> repository.save(OutboxOperationEntity.pending(type, account, key, correlation, now)).id);
    }
}
