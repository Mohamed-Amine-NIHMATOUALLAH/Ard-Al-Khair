package ma.ardalkhair.disease.service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DiagnosticOutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(DiagnosticOutboxDispatcher.class);
    private final JdbcTemplate database;
    private final RabbitTemplate rabbit;

    public DiagnosticOutboxDispatcher(JdbcTemplate database, RabbitTemplate rabbit) {
        this.database = database;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${disease.outbox.poll-ms:1000}")
    @Transactional
    public void dispatch() {
        var rows = database.query("""
                SELECT id, exchange_name, routing_key, payload
                FROM disease_event_outbox WHERE available_at <= CURRENT_TIMESTAMP
                ORDER BY created_at LIMIT 12 FOR UPDATE SKIP LOCKED
                """, (rs, i) -> new Event(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4)));
        for (var event : rows) {
            try {
                var properties = new MessageProperties();
                properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                properties.setMessageId(event.id().toString());
                var correlation = new CorrelationData(event.id().toString());
                rabbit.send(event.exchange(), event.key(),
                        new Message(event.payload().getBytes(StandardCharsets.UTF_8), properties), correlation);
                var confirmation = correlation.getFuture().get(3, TimeUnit.SECONDS);
                if (!confirmation.isAck() || correlation.getReturned() != null) {
                    throw new IllegalStateException("Événement sans destination ou non confirmé");
                }
                database.update("DELETE FROM disease_event_outbox WHERE id = ?", event.id());
            } catch (Exception error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                log.warn("Publication différée pour un événement de diagnostic ({})", error.getClass().getSimpleName());
                database.update("""
                        UPDATE disease_event_outbox SET attempts = attempts + 1,
                        available_at = CURRENT_TIMESTAMP + INTERVAL '10 seconds' WHERE id = ?
                        """, event.id());
                break;
            }
        }
    }

    private record Event(UUID id, String exchange, String key, String payload) {}
}
