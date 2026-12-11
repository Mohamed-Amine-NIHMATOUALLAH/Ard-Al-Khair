package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.enums.RecalculationAttemptStatus;

public record RecalculationHistoryResponse(
        UUID id,
        UUID parcelId,
        UUID previousRecommendationId,
        UUID calculationJobId,
        RecalculationAttemptStatus status,
        String reason,
        Instant createdAt) { }
