package ma.ardalkhair.irrigation.mappers;

import ma.ardalkhair.irrigation.dtos.CalculationStatusResponse;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.IrrigationRecommendation;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

@Component
public class IrrigationMapper {
    private final ObjectMapper objectMapper;

    public IrrigationMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public CalculationStatusResponse status(IrrigationCalculationJob job, IrrigationRecommendation result) {
        return new CalculationStatusResponse(job.getId(), job.getParcelId(), job.getFarmId(), job.getCropId(),
                job.getOperation(), job.getStatus(), job.getScientificOutcome(), job.getCorrelationId(),
                job.getErrorCode(), job.getErrorDetail(), job.getCreatedAt(), job.getExpiresAt(),
                job.getCompletedAt(), result == null ? null : read(result.getResponseJson()).path("result"),
                job.getReviewEmail(), job.getHumanDecision(), job.getHumanNote(), job.getReviewedAt());
    }

    public JsonNode read(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Persisted scientific JSON is unreadable.", exception);
        }
    }
}
