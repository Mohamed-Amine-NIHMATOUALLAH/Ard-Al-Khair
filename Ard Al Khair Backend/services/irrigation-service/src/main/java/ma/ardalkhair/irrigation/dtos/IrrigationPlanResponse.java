package ma.ardalkhair.irrigation.dtos;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import tools.jackson.databind.JsonNode;

public record IrrigationPlanResponse(
        UUID id,
        UUID parcelId,
        UUID recommendationId,
        UUID revisesPlanId,
        PlanStatus status,
        JsonNode scientificProposal,
        Instant scheduledStart,
        Instant scheduledEnd,
        String creationReason,
        Instant createdAt,
        Instant confirmedAt,
        String decidedBy,
        String decisionReason,
        long version) { }
