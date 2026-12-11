package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import tools.jackson.databind.JsonNode;

public record CreateCalculationRequest(
        @NotNull CalculationOperation operation,
        @NotNull UUID parcelId,
        @NotBlank @Size(max = 128) String farmId,
        @NotBlank @Size(max = 128) String cropId,
        @NotNull JsonNode payload,
        Instant expiresAt) { }
