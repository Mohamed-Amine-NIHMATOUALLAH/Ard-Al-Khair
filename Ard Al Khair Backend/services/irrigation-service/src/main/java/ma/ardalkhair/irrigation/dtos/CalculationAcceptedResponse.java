package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.enums.CalculationStatus;

public record CalculationAcceptedResponse(
        UUID taskId,
        String correlationId,
        String contractVersion,
        CalculationStatus status,
        Instant expiresAt,
        String statusUrl) { }
