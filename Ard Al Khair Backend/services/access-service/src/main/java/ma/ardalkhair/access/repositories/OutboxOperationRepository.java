package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ma.ardalkhair.access.entities.OutboxOperationEntity;

public interface OutboxOperationRepository extends JpaRepository<OutboxOperationEntity, UUID> {
    @Modifying
    @Query(value="update access_outbox_operation set status='PENDING', next_attempt_at=:now, updated_at=:now where status='PROCESSING' and updated_at < :stale", nativeQuery=true)
    int recoverStale(@Param("now") Instant now, @Param("stale") Instant stale);
    Optional<OutboxOperationEntity> findByIdempotencyKey(String key);
    @Query(value="select * from access_outbox_operation where status='PENDING' and next_attempt_at <= :now order by created_at limit :limit for update skip locked", nativeQuery=true)
    List<OutboxOperationEntity> claimable(@Param("now") Instant now, @Param("limit") int limit);
}
