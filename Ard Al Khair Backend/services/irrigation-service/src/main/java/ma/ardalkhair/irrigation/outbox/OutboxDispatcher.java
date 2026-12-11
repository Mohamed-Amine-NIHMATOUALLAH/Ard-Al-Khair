package ma.ardalkhair.irrigation.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.OutboxEvent;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.OutboxEventRepository;

@Component
public class OutboxDispatcher {
    private static final Logger logger = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final String EXCHANGE = "irrigation.engine";
    private final OutboxEventRepository events;
    private final IrrigationCalculationJobRepository jobs;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final Duration confirmTimeout;
    private final int maxAttempts;

    public OutboxDispatcher(OutboxEventRepository events, IrrigationCalculationJobRepository jobs,
            RabbitTemplate rabbitTemplate, ObjectMapper objectMapper, PlatformTransactionManager transactionManager,
            @Value("${ard.irrigation.outbox.confirm-timeout:PT5S}") Duration confirmTimeout,
            @Value("${ard.irrigation.outbox.max-attempts:5}") int maxAttempts) {
        this.events = events;
        this.jobs = jobs;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.confirmTimeout = confirmTimeout;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${ard.irrigation.scheduler.poll-delay:PT30S}")
    public void dispatchDue() {
        events.findByPublishedAtIsNullAndFailedAtIsNullAndAvailableAtBeforeOrderByCreatedAtAsc(
                        Instant.now(), PageRequest.of(0, 20))
                .stream()
                .map(OutboxEvent::getId)
                .forEach(eventId -> transactionTemplate.executeWithoutResult(status -> dispatch(eventId)));
    }

    @Transactional
    public void dispatch(java.util.UUID eventId) {
        OutboxEvent event = events.findById(eventId).orElse(null);
        if (event == null || event.getPublishedAt() != null || event.getFailedAt() != null
                || event.getAvailableAt().isAfter(Instant.now())) return;
        IrrigationCalculationJob job = jobs.findById(event.getCalculationJobId())
                .orElseThrow(() -> new IrrigationNotFoundException("Outbox calculation job is missing."));
        if (!job.getExpiresAt().isAfter(Instant.now())) {
            job.expire(Instant.now());
            event.markFailed(Instant.now());
            return;
        }
        try {
            sendConfirmed(event);
            event.markPublished(Instant.now());
            job.markPublished();
        } catch (Exception exception) {
            int attempt = event.getAttempts() + 1;
            if (attempt >= maxAttempts) {
                event.recordFailure("Publisher confirmation failed: " + safeMessage(exception), Instant.now());
                event.markFailed(Instant.now());
                job.fail("publisher_unavailable", "The request could not be published after bounded retries.",
                        Instant.now());
                logger.error("Irrigation request {} failed after {} publication attempts", job.getId(), attempt);
            } else {
                long delaySeconds = Math.min(60, 1L << Math.min(attempt, 6));
                event.recordFailure("Publisher confirmation failed: " + safeMessage(exception),
                        Instant.now().plusSeconds(delaySeconds));
                logger.warn("Irrigation request {} publication attempt {} failed; retry scheduled",
                        job.getId(), attempt);
            }
        }
    }

    private void sendConfirmed(OutboxEvent event) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding("utf-8");
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(event.getCalculationJobId().toString());
        properties.setCorrelationId(extractCorrelationId(event.getPayloadJson()));
        properties.setHeader("contract_version", "a07.v1");
        CorrelationData confirmation = new CorrelationData(event.getId().toString());
        rabbitTemplate.send(EXCHANGE, event.getRoutingKey(),
                new Message(event.getPayloadJson().getBytes(java.nio.charset.StandardCharsets.UTF_8), properties),
                confirmation);
        var result = confirmation.getFuture().get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!result.ack()) throw new IllegalStateException("Broker negatively acknowledged request publication.");
        if (confirmation.getReturned() != null) {
            throw new IllegalStateException("Broker returned an unroutable irrigation request.");
        }
    }

    private String extractCorrelationId(String envelope) {
        try {
            var value = objectMapper.readTree(envelope).path("correlation_id");
            if (!value.isTextual()) throw new IllegalArgumentException("Outbox envelope has no correlation id.");
            return value.asString();
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Outbox envelope is invalid JSON.", exception);
        }
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null ? exception.getClass().getSimpleName()
                : message.substring(0, Math.min(message.length(), 300));
    }
}
