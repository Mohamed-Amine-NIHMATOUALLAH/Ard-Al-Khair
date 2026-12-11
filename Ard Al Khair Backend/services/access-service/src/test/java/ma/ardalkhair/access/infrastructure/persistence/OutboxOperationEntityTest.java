package ma.ardalkhair.access.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.entities.OutboxOperationEntity;
import org.junit.jupiter.api.Test;

class OutboxOperationEntityTest {
    @Test void createsPendingIdempotentOperationWithoutSecrets() {
        var now = Instant.parse("2026-12-03T00:00:00Z");
        var id = UUID.randomUUID();
        var operation = OutboxOperationEntity.pending("BLOCK", id, id+":block", UUID.randomUUID(), now);
        assertThat(operation.id).isNotNull();
        assertThat(operation.status).isEqualTo(OutboxOperationEntity.Status.PENDING);
        assertThat(operation.attempts).isZero();
        assertThat(operation.nextAttemptAt).isEqualTo(now);
        assertThat(operation.idempotencyKey).doesNotContain("token", "secret", "password");
    }
}
