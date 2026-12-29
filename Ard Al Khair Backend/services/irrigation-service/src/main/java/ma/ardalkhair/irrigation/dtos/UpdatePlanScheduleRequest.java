package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdatePlanScheduleRequest(
        @NotNull Instant scheduledStart,
        @NotNull Instant scheduledEnd,
        @Size(max = 500) String reason) { }
