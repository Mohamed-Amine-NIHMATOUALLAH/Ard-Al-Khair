package ma.ardalkhair.sensor.dtos.request;

import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSensorRequest(@NotNull UUID parcelleId, @NotBlank @Size(max = 120) String nom,
        @NotBlank @Size(max = 40) String type, @NotBlank @Size(max = 20) String unite) {
}
