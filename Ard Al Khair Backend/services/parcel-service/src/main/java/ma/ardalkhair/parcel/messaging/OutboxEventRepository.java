package ma.ardalkhair.parcel.messaging;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findByPublishedAtIsNullAndFailedAtIsNullAndAvailableAtBeforeOrderByCreatedAtAsc(
            Instant now, Pageable pageable);
}
