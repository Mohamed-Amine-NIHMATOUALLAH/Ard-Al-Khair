package ma.ardalkhair.parcel.messaging;

import tools.jackson.databind.ObjectMapper;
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
                .put("sourceService", "parcel-service")
                .put("module", "parcel")
                .put("action", type)
                .put("parcelId", parcelId.toString())
                .put("status", status);
        if (payload != null) event.set("payload", mapper.valueToTree(payload));
        events.save(new OutboxEvent(UUID.fromString(event.get("eventId").asString()), type,
                aggregateId, subject, event.toString(), java.time.Instant.now()));
    }
}
