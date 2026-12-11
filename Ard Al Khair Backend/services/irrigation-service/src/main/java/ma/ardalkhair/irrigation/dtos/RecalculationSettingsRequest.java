package ma.ardalkhair.irrigation.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RecalculationSettingsRequest(
        boolean enabled,
        @NotNull @Positive Integer intervalHours) { }
