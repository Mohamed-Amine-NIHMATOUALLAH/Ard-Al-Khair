package ma.ardalkhair.irrigation.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompletePlanRequest(
        @NotNull Instant executedAt,
        @NotNull @DecimalMin("0.0") BigDecimal volumeM3,
        @DecimalMin("0.0") BigDecimal netDoseMm,
        @DecimalMin("0.0") BigDecimal grossDoseMm,
        @DecimalMin("0.0") BigDecimal durationMinutes,
        @Size(max = 80) String method,
        @Size(max = 1000) String notes) { }
