package ma.ardalkhair.dashboard.dtos.response;

import java.time.Instant;
import java.util.UUID;

public record SensorResponse(
        UUID id,
        UUID parcelleId,
        String nom,
        String type,
        String unite,
        boolean actif,
        Instant creeLe,
        Instant modifieLe,
        long version
) {}
