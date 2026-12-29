package ma.ardalkhair.sensor.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class HistoryEventPublisher {
    private final OutboxEventRepository events;
    private final ObjectMapper mapper;

    public HistoryEventPublisher(OutboxEventRepository events, ObjectMapper mapper) {
        this.events = events;
        this.mapper = mapper;
    }

    public void publish(String type, String subject, UUID aggregateId, UUID parcelId, String status, Object payload) {
        var event = mapper.createObjectNode()
                .put("eventId", UUID.randomUUID().toString())
                .put("eventType", type)
                .put("aggregateId", aggregateId.toString())
                .put("userSubject", subject)
                .put("sourceService", "sensor-service")
                .put("module", "sensor")
                .put("action", type)
                .put("status", status);
        if (parcelId == null) event.putNull("parcelId");
        else event.put("parcelId", parcelId.toString());
        if (payload != null) event.set("payload", mapper.valueToTree(payload));
        events.save(new OutboxEvent(UUID.fromString(event.get("eventId").asText()), type,
                aggregateId, subject, event.toString(), java.time.Instant.now()));
    }
}
