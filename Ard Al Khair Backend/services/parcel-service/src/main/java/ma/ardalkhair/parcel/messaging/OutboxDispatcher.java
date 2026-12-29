package ma.ardalkhair.parcel.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Component
public class OutboxDispatcher {
    private static final String EXCHANGE = "ard.history";
    private final OutboxEventRepository events;
    private final RabbitTemplate rabbit;

    public OutboxDispatcher(OutboxEventRepository events, RabbitTemplate rabbit) {
        this.events = events; this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${ard.history.outbox.poll-delay-ms:5000}")
    @Transactional
    public void dispatchDue() {
        events.findByPublishedAtIsNullAndFailedAtIsNullAndAvailableAtBeforeOrderByCreatedAtAsc(
                        Instant.now(), PageRequest.of(0, 20))
                .forEach(this::dispatch);
    }

    private void dispatch(OutboxEvent event) {
        try {
            var properties = new MessageProperties();
            properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            properties.setMessageId(event.getId().toString());
            rabbit.send(EXCHANGE, "history.event",
                    new Message(event.getPayloadJson().getBytes(StandardCharsets.UTF_8), properties));
            event.markPublished(Instant.now());
        } catch (Exception failure) {
            int attempt = event.getAttempts() + 1;
            if (attempt >= 5) event.markFailed(Instant.now());
            else event.recordFailure(message(failure), Instant.now().plusSeconds(Math.min(60, 1L << attempt)));
        }
    }

    private static String message(Exception failure) {
        var message = failure.getMessage();
        return message == null ? failure.getClass().getSimpleName() : message.substring(0, Math.min(500, message.length()));
    }
}
