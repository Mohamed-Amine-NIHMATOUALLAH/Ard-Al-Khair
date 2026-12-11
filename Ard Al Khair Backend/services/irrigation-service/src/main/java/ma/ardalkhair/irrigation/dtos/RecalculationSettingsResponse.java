package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;

public record RecalculationSettingsResponse(
        UUID parcelId,
        boolean enabled,
        int intervalHours,
        Instant nextDueAt,
        String automationStatus,
        long version) { }
