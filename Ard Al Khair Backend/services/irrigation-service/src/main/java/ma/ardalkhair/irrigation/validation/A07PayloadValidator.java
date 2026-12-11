package ma.ardalkhair.irrigation.validation;

import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class A07PayloadValidator {
    public void validate(CreateCalculationRequest request) {
        JsonNode payload = request.payload();
        if (!payload.isObject()) {
            throw new IllegalArgumentException("The scientific payload must be a JSON object.");
        }
        JsonNode calculation = switch (request.operation()) {
            case FORECAST, WATER_NEEDS, RECOMMENDATION -> payload;
            case SCENARIOS -> payload.path("calculation");
            default -> null;
        };
        if (calculation != null) {
            JsonNode context = calculation.path("calculation_request").path("context");
            if (context.isMissingNode()) {
                throw new IllegalArgumentException("The a07.v1 calculation context is required.");
            }
            requireSame("parcel_id", request.parcelId().toString(), context);
            requireSame("farm_id", request.farmId(), context);
            requireSame("crop_id", request.cropId(), context);
        } else if (request.operation() == CalculationOperation.SCHEDULE) {
            requireObject(payload, "recommendation");
            requireObject(payload, "available_slots");
            requireValue(payload, "now");
        } else if (request.operation() == CalculationOperation.RECALCULATE) {
            requireObject(payload, "previous_snapshot");
            requireObject(payload, "current_snapshot");
            requireObject(payload, "previous_recommendation");
            requireValue(payload, "calculation_at");
        }

        JsonNode context = payload.path("calculation_request").path("context");
        if (context.isMissingNode()) context = payload.path("calculation").path("calculation_request").path("context");
        String mode = context.path("mode").asString("");
        if (mode.equals("operational") && containsSyntheticFlag(payload)) {
            throw new IrrigationConflictException("Synthetic inputs cannot be submitted as operational data.");
        }
    }

    private static void requireSame(String field, String expected, JsonNode context) {
        if (!expected.equals(context.path(field).asString())) {
            throw new IrrigationConflictException("The request context does not match the authorized parcel.");
        }
    }

    private static void requireObject(JsonNode value, String field) {
        if (!value.path(field).isObject() && !value.path(field).isArray()) {
            throw new IllegalArgumentException("Required a07.v1 payload field is missing: " + field);
        }
    }

    private static void requireValue(JsonNode value, String field) {
        if (!value.hasNonNull(field)) {
            throw new IllegalArgumentException("Required a07.v1 payload field is missing: " + field);
        }
    }

    private static boolean containsSyntheticFlag(JsonNode value) {
        if (!value.isObject() && !value.isArray()) return false;
        if (value.has("synthetic") && value.path("synthetic").asBoolean()) return true;
        var fields = value.properties();
        for (var field : fields) {
            if (containsSyntheticFlag(field.getValue())) return true;
        }
        return false;
    }
}
