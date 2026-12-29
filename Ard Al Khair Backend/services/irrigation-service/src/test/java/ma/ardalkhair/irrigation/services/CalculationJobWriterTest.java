package ma.ardalkhair.irrigation.services;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import ma.ardalkhair.irrigation.repositories.OutboxEventRepository;
import ma.ardalkhair.irrigation.repositories.RecalculationHistoryRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class CalculationJobWriterTest {
    private final IrrigationCalculationJobRepository jobs = mock(IrrigationCalculationJobRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final IrrigationRecommendationRepository recommendations =
            mock(IrrigationRecommendationRepository.class);
    private final RecalculationHistoryRepository recalculationHistory =
            mock(RecalculationHistoryRepository.class);
    private final CalculationJobWriter writer = new CalculationJobWriter(jobs, outbox, recommendations,
            recalculationHistory, mock(IrrigationDataAssemblyService.class), 
            new ObjectMapper(), java.time.Duration.ofMinutes(10));

    @Test
    void idempotencyKeyCannotBeReusedForAnotherFarmOrCrop() {
        UUID jobId = UUID.randomUUID();
        UUID parcelId = UUID.randomUUID();
        Instant now = Instant.now();
        IrrigationCalculationJob existing = new IrrigationCalculationJob(jobId, "owner", parcelId,
                "farm-a", "crop-a", CalculationOperation.FORECAST, "correlation",
                "{\"observations\":[]}", now, now.plusSeconds(600));
        CreateCalculationRequest request = new CreateCalculationRequest(CalculationOperation.FORECAST,
                parcelId, "farm-b", "crop-a", payload(), null);
        when(jobs.findById(jobId)).thenReturn(Optional.of(existing));

        assertThrows(IrrigationConflictException.class,
                () -> writer.create(request, "owner", jobId, "retry-correlation"));
        verify(outbox, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void matchingIdempotentRequestReturnsOriginalAcceptedJob() {
        UUID jobId = UUID.randomUUID();
        UUID parcelId = UUID.randomUUID();
        Instant now = Instant.now();
        IrrigationCalculationJob existing = new IrrigationCalculationJob(jobId, "owner", parcelId,
                "farm-a", "crop-a", CalculationOperation.FORECAST, "original-correlation",
                "{\"observations\":[]}", now, now.plusSeconds(600));
        CreateCalculationRequest request = new CreateCalculationRequest(CalculationOperation.FORECAST,
                parcelId, "farm-a", "crop-a", payload(), null);
        when(jobs.findById(jobId)).thenReturn(Optional.of(existing));

        var accepted = writer.create(request, "owner", jobId, "new-correlation");

        org.junit.jupiter.api.Assertions.assertEquals(jobId, accepted.taskId());
        org.junit.jupiter.api.Assertions.assertEquals("original-correlation", accepted.correlationId());
        verify(outbox, never()).save(org.mockito.ArgumentMatchers.any());
    }

    private static JsonNode payload() {
        return new ObjectMapper().readTree("{\"observations\":[]}");
    }
}
