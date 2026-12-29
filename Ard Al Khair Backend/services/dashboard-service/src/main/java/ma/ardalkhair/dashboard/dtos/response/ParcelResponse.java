package ma.ardalkhair.dashboard.dtos.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ParcelResponse(
        UUID id,
        String nom,
        BigDecimal superficieHectares,
        String localisation,
        BigDecimal latitude,
        BigDecimal longitude,
        Instant creeLe,
        Instant modifieLe,
        long version
) {}
