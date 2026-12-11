package ma.ardalkhair.sensor.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateSensorRequest(@NotBlank @Size(max = 120) String nom, @NotBlank @Size(max = 40) String type,
        @NotBlank @Size(max = 20) String unite, boolean actif, @NotNull @PositiveOrZero Long version) {
}
