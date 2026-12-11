package ma.ardalkhair.sensor.dtos.request;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.validation.constraints.NotNull;

public record CreateMeasurementRequest(@NotNull BigDecimal valeur, @NotNull Instant mesureeLe) {
}
