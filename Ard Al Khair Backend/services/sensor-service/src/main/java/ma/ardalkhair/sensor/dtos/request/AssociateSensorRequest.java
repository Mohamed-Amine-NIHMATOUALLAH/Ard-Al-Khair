package ma.ardalkhair.sensor.dtos.request;

import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AssociateSensorRequest(UUID parcelleId, @NotNull @PositiveOrZero Long version) {
}
