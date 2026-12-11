package ma.ardalkhair.irrigation.messaging;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.IrrigationRecommendation;
import ma.ardalkhair.irrigation.entities.ProcessedMessage;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import ma.ardalkhair.irrigation.repositories.ProcessedMessageRepository;
import org.springframework.amqp.core.Message;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class IrrigationMessageProcessor {
    private final IrrigationCalculationJobRepository jobs;
    private final IrrigationRecommendationRepository recommendations;
    private final ProcessedMessageRepository processedMessages;
    private final QuarantinePublisher quarantine;
    private final ObjectMapper objectMapper;

    public IrrigationMessageProcessor(IrrigationCalculationJobRepository jobs,
            IrrigationRecommendationRepository recommendations, ProcessedMessageRepository processedMessages,
            QuarantinePublisher quarantine, ObjectMapper objectMapper) {
        this.jobs = jobs;
        this.recommendations = recommendations;
        this.processedMessages = processedMessages;
        this.quarantine = quarantine;
        this.objectMapper = objectMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public void processResult(Message message, String queue) throws Exception {
        String messageId = message.getMessageProperties().getMessageId();
        String correlationId = message.getMessageProperties().getCorrelationId();
        String digest = sha256(message.getBody());
        String key = "RESULT:" + (messageId == null ? digest : messageId);
        try {
            if (alreadyProcessed(key, digest)) return;
        } catch (IllegalStateException exception) {
            quarantineAndRecord(message, queue, "message_id_body_conflict", key,
                    messageId, correlationId, digest);
            return;
        }

        JsonNode envelope;
        try {
            envelope = objectMapper.readTree(message.getBody());
        } catch (JacksonException exception) {
            quarantineAndRecord(message, queue, "invalid_json", key, messageId, correlationId, digest);
            return;
        }
        String bodyMessageId = text(envelope, "message_id");
        String bodyCorrelationId = text(envelope, "correlation_id");
        String requestMessageId = text(envelope, "request_message_id");
        if (!"a07.v1".equals(text(envelope, "contract_version"))
                || bodyMessageId == null || bodyCorrelationId == null || requestMessageId == null
                || !bodyMessageId.equals(messageId) || !bodyCorrelationId.equals(correlationId)) {
            quarantineAndRecord(message, queue, "contract_or_properties_mismatch", key,
                    messageId, correlationId, digest);
            return;
        }

        UUID jobId;
        CalculationOperation operation;
        ScientificOutcome outcome;
        try {
            jobId = UUID.fromString(requestMessageId);
            operation = CalculationOperation.valueOf(text(envelope, "operation"));
            outcome = ScientificOutcome.valueOf(text(envelope, "status"));
        } catch (RuntimeException exception) {
            quarantineAndRecord(message, queue, "invalid_result_identity_or_status", key,
                    messageId, correlationId, digest);
            return;
        }
        IrrigationCalculationJob job = jobs.findById(jobId).orElse(null);
        if (job == null || !job.getCorrelationId().equals(correlationId)
                || job.getOperation() != operation || !envelope.path("result").isObject()) {
            quarantineAndRecord(message, queue, "unmatched_result", key, messageId, correlationId, digest);
            return;
        }
        if (job.getStatus() == CalculationStatus.COMPLETED) {
            if (messageId.equals(job.getResultMessageId())) {
                processedMessages.save(processed(key, messageId, correlationId, digest, "DUPLICATE"));
                return;
            }
            quarantineAndRecord(message, queue, "conflicting_result", key, messageId, correlationId, digest);
            return;
        }
        if (job.getStatus() == CalculationStatus.FAILED || job.getStatus() == CalculationStatus.EXPIRED) {
            quarantineAndRecord(message, queue, "result_for_terminal_job", key, messageId, correlationId, digest);
            return;
        }

        job.complete(messageId, outcome, Instant.now());
        recommendations.save(new IrrigationRecommendation(UUID.randomUUID(), job,
                new String(message.getBody(), StandardCharsets.UTF_8), Instant.now()));
        processedMessages.save(processed(key, messageId, correlationId, digest, outcome.name()));
    }

    @Transactional(rollbackFor = Exception.class)
    public void processDeadLetter(Message message, String queue) throws Exception {
        String messageId = message.getMessageProperties().getMessageId();
        String correlationId = message.getMessageProperties().getCorrelationId();
        String digest = sha256(message.getBody());
        String key = "DLQ:" + (messageId == null ? digest : messageId);
        try {
            if (alreadyProcessed(key, digest)) return;
        } catch (IllegalStateException exception) {
            quarantineAndRecord(message, queue, "message_id_body_conflict", key,
                    messageId, correlationId, digest);
            return;
        }
        JsonNode envelope;
        try {
            envelope = objectMapper.readTree(message.getBody());
        } catch (JacksonException exception) {
            quarantineAndRecord(message, queue, "invalid_dead_letter_json", key,
                    messageId, correlationId, digest);
            return;
        }
        String requestId = text(envelope, "request_message_id");
        String bodyMessageId = text(envelope, "message_id");
        String bodyCorrelationId = text(envelope, "correlation_id");
        if (!"a07.v1".equals(text(envelope, "contract_version"))
                || requestId == null || bodyMessageId == null || !bodyMessageId.equals(messageId)
                || !java.util.Objects.equals(bodyCorrelationId, correlationId)) {
            quarantineAndRecord(message, queue, "invalid_dead_letter_envelope", key,
                    messageId, correlationId, digest);
            return;
        }
        UUID jobId;
        try {
            jobId = UUID.fromString(requestId);
        } catch (IllegalArgumentException exception) {
            quarantineAndRecord(message, queue, "unmatched_dead_letter", key,
                    messageId, correlationId, digest);
            return;
        }
        IrrigationCalculationJob job = jobs.findById(jobId).orElse(null);
        if (job == null || !job.getCorrelationId().equals(bodyCorrelationId)) {
            quarantineAndRecord(message, queue, "unmatched_dead_letter", key,
                    messageId, correlationId, digest);
            return;
        }
        String code = text(envelope.path("error"), "code");
        if ("request_expired".equals(code)) {
            job.expire(Instant.now());
        } else {
            job.fail(code == null ? "engine_failed" : code,
                    safeDetail(text(envelope.path("error"), "message")), Instant.now());
        }
        processedMessages.save(processed(key, messageId, correlationId, digest, "FAILED"));
    }

    private boolean alreadyProcessed(String key, String digest) throws Exception {
        var previous = processedMessages.findByIdempotencyKey(key);
        if (previous.isEmpty()) return false;
        if (previous.get().getPayloadSha256().equals(digest)) return true;
        throw new IllegalStateException("A processed AMQP message id was reused with a different body.");
    }

    private void quarantineAndRecord(Message message, String queue, String reason, String key,
            String messageId, String correlationId, String digest) throws Exception {
        try {
            if (alreadyProcessed(key, digest)) return;
        } catch (IllegalStateException conflict) {
            key = key + ":" + digest.substring(0, 16);
            if (processedMessages.existsById(key)) return;
        }
        quarantine.transfer(message, queue, reason);
        processedMessages.save(processed(key, messageId, correlationId, digest, "QUARANTINED"));
    }

    private static ProcessedMessage processed(String key, String id, String correlation,
            String digest, String disposition) {
        return new ProcessedMessage(key, id, correlation, digest, disposition, Instant.now());
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() ? value.asString() : null;
    }

    private static String safeDetail(String value) {
        return value == null ? "The scientific engine rejected or expired the request."
                : value.substring(0, Math.min(value.length(), 500));
    }

    private static String sha256(byte[] body) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
    }
}
