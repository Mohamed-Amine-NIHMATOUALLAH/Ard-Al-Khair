package ma.ardalkhair.dashboard.dtos.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MeasurementResponse(
        UUID id,
        UUID capteurId,
        BigDecimal valeur,
        Instant mesureeLe,
        Instant creeeLe
) {}
