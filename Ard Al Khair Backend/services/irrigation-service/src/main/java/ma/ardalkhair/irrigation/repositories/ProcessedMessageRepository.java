package ma.ardalkhair.irrigation.repositories;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ma.ardalkhair.irrigation.entities.ProcessedMessage;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, String> {
    Optional<ProcessedMessage> findByIdempotencyKey(String idempotencyKey);
}
