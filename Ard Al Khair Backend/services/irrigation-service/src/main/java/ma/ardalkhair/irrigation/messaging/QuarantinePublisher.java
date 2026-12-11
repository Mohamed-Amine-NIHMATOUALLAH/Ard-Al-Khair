package ma.ardalkhair.irrigation.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ma.ardalkhair.irrigation.config.RabbitConfiguration;

@Component
public class QuarantinePublisher {
    private final RabbitTemplate rabbitTemplate;
    private final Duration confirmTimeout;

    public QuarantinePublisher(RabbitTemplate rabbitTemplate,
            @Value("${ard.irrigation.outbox.confirm-timeout:PT5S}") Duration confirmTimeout) {
        this.rabbitTemplate = rabbitTemplate;
        this.confirmTimeout = confirmTimeout;
    }

    public void transfer(Message source, String sourceQueue, String reason) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(source.getMessageProperties().getContentType());
        properties.setContentEncoding(source.getMessageProperties().getContentEncoding());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(source.getMessageProperties().getMessageId());
        properties.setCorrelationId(source.getMessageProperties().getCorrelationId());
        Map<String, Object> headers = new HashMap<>(source.getMessageProperties().getHeaders());
        headers.put("x-original-queue", sourceQueue);
        headers.put("x-quarantine-reason", reason.substring(0, Math.min(reason.length(), 200)));
        headers.put("x-quarantined-at", Instant.now().toString());
        properties.setHeaders(headers);

        String messageId = properties.getMessageId();
        if (messageId == null || messageId.isBlank()) {
            messageId = java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(source.getBody()));
            properties.setMessageId(messageId);
        }
        CorrelationData confirmation = new CorrelationData("quarantine:" + messageId);
        rabbitTemplate.send("", RabbitConfiguration.QUARANTINE_QUEUE,
                new Message(source.getBody(), properties), confirmation);
        var result = confirmation.getFuture().get(confirmTimeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!result.ack() || confirmation.getReturned() != null) {
            throw new IllegalStateException("Quarantine transfer was not confirmed by RabbitMQ.");
        }
    }
}
