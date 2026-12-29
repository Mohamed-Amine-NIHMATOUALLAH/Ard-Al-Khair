package ma.ardalkhair.history.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface HistoryEventRepository extends JpaRepository<HistoryEvent, UUID>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<HistoryEvent> {
  boolean existsByEventId(String eventId);
  java.util.Optional<HistoryEvent> findByIdAndUserSubject(UUID id, String userSubject);
}
