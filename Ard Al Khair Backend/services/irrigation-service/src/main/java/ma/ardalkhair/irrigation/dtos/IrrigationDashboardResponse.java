package ma.ardalkhair.irrigation.dtos;

import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record IrrigationDashboardResponse(
        String schemaVersion,
        UUID parcelId,
        String farmId,
        String cropId,
        JsonNode scientificResult,
        List<CalculationStatusResponse> pendingCalculations,
        String dataAvailability) { }
