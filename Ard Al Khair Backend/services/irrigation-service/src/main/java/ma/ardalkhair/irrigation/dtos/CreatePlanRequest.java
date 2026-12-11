package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatePlanRequest(
        @NotNull UUID calculationJobId,
        UUID revisesPlanId,
        Instant scheduledStart,
        Instant scheduledEnd,
        @Size(max = 500) String reason) { }
