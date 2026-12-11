package ma.ardalkhair.irrigation.services;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import ma.ardalkhair.irrigation.dtos.CalculationAcceptedResponse;
import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.OutboxEvent;
import ma.ardalkhair.irrigation.entities.RecalculationHistory;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.RecalculationAttemptStatus;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import ma.ardalkhair.irrigation.repositories.OutboxEventRepository;
import ma.ardalkhair.irrigation.repositories.RecalculationHistoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class CalculationJobWriter {
    private static final String REQUEST_ROUTING_KEY = "irrigation.engine.request";
    private final IrrigationCalculationJobRepository jobs;
    private final OutboxEventRepository outbox;
    private final IrrigationRecommendationRepository recommendations;
    private final RecalculationHistoryRepository recalculationHistory;
    private final ObjectMapper objectMapper;
    private final Duration defaultExpiry;

    public CalculationJobWriter(IrrigationCalculationJobRepository jobs, OutboxEventRepository outbox,
            IrrigationRecommendationRepository recommendations, RecalculationHistoryRepository recalculationHistory,
            ObjectMapper objectMapper,
            @Value("${ard.irrigation.request-expiry:PT10M}") Duration defaultExpiry) {
        this.jobs = jobs;
        this.outbox = outbox;
        this.recommendations = recommendations;
        this.recalculationHistory = recalculationHistory;
        this.objectMapper = objectMapper;
        this.defaultExpiry = defaultExpiry;
    }

    @Transactional
    public CalculationAcceptedResponse create(CreateCalculationRequest request, String ownerSubject,
            UUID taskId, String correlationId) {
        String payloadJson = writeJson(request.payload());
        var existing = jobs.findById(taskId).orElse(null);
        if (existing != null) {
            if (!existing.getOwnerSubject().equals(ownerSubject)) {
                throw new IrrigationNotFoundException("Calcul de l'irrigation introuvable.");
            }
            if (!existing.getRequestPayload().equals(payloadJson)
                    || !existing.getParcelId().equals(request.parcelId())
                    || !existing.getFarmId().equals(request.farmId())
                    || !existing.getCropId().equals(request.cropId())
                    || !existing.getOperation().equals(request.operation())) {
                throw new IrrigationConflictException("Idempotency-Key déjà utilisé avec une autre demande.");
            }
            return accepted(existing);
        }

        Instant now = Instant.now();
        Instant expiresAt = request.expiresAt() == null ? now.plus(defaultExpiry) : request.expiresAt();
        if (!expiresAt.isAfter(now) || expiresAt.isAfter(now.plus(Duration.ofHours(24)))) {
            throw new IllegalArgumentException("La date d'expiration doit être future et inférieure à 24 heures.");
        }
        var job = new IrrigationCalculationJob(taskId, ownerSubject, request.parcelId(), request.farmId(),
                request.cropId(), request.operation(), correlationId, payloadJson, now, expiresAt);
        jobs.save(job);

        String envelope = writeJson(Map.of(
                "contract_version", "a07.v1",
                "message_id", taskId.toString(),
                "correlation_id", correlationId,
                "operation", request.operation().name(),
                "issued_at", now.toString(),
                "expires_at", expiresAt.toString(),
                "payload", request.payload()));
        outbox.save(new OutboxEvent(UUID.randomUUID(), taskId, REQUEST_ROUTING_KEY, envelope, now));

        if (request.operation() == CalculationOperation.RECALCULATE) {
            UUID previousRecommendation = recommendations
                    .findFirstByOwnerSubjectAndParcelIdOrderByCreatedAtDesc(ownerSubject, request.parcelId())
                    .map(r -> r.getId())
                    .orElse(null);
            recalculationHistory.save(new RecalculationHistory(UUID.randomUUID(), ownerSubject, request.parcelId(),
                    previousRecommendation, taskId, RecalculationAttemptStatus.SUBMITTED,
                    "Recalcul manuel soumis par l'utilisateur.", now));
        }
        return accepted(job);
    }

    private CalculationAcceptedResponse accepted(IrrigationCalculationJob job) {
        return new CalculationAcceptedResponse(job.getId(), job.getCorrelationId(), "a07.v1", job.getStatus(),
                job.getExpiresAt(), "/api/v1/irrigation/calculations/" + job.getId());
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Le payload scientifique ne peut pas être sérialisé.", exception);
        }
    }
}
