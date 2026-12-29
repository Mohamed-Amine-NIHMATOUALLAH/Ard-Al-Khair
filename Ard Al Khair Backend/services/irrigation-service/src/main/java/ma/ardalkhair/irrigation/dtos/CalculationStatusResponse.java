package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;
import tools.jackson.databind.JsonNode;

public record CalculationStatusResponse(
        UUID taskId,
        UUID parcelId,
        String farmId,
        String cropId,
        CalculationOperation operation,
        CalculationStatus status,
        ScientificOutcome scientificOutcome,
        String correlationId,
        String errorCode,
        String errorDetail,
        Instant createdAt,
        Instant expiresAt,
        Instant completedAt,
        JsonNode result,
        String reviewEmail,
        String humanDecision,
        String humanNote,
        Instant reviewedAt) { }
