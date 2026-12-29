package ma.ardalkhair.disease.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DiagnosticEvents {
    private final JdbcTemplate database;
    private final ObjectMapper mapper;

    public DiagnosticEvents(JdbcTemplate database, ObjectMapper mapper) {
        this.database = database;
        this.mapper = mapper;
    }

    public void record(String type, String owner, String actor, UUID reference, String parcelId,
                       String parcelName, String status, String description, String disease) {
        String key = type + ":" + reference;
        UUID eventId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        var now = Instant.now();
        var details = mapper.createObjectNode().put("parcelName", parcelName).put("disease", disease);
        var history = mapper.createObjectNode()
                .put("eventId", key)
                .put("eventType", type)
                .put("sourceService", "disease-service")
                .put("module", "diagnostic")
                .put("userSubject", owner)
                .put("actorId", actor)
                .put("actorType", actor.equals(owner) ? "USER" : "ADVISOR")
                .put("occurredAt", now.toString())
                .put("entityType", "DiseasePrediction")
                .put("aggregateId", reference.toString())
                .put("correlationId", reference.toString())
                .put("status", status)
                .put("description", description)
                .put("parcelId", parcelId);
        history.set("payload", details);
        save(eventId, "ard.history", "history.event", history.toString());

        String priority = switch (type) {
            case "DISEASE_ANALYSIS_FAILED", "DISEASE_REVIEW_REQUIRED", "DISEASE_DETECTED" -> "AVERTISSEMENT";
            default -> "INFO";
        };
        var notification = mapper.createObjectNode()
                .put("version", "1").put("cleIdempotence", key)
                .put("sourceEvenementId", eventId.toString()).put("serviceProducteur", "disease-service")
                .put("typeEvenement", type).put("typeNotification", "DIAGNOSTIC").put("priorite", priority)
                .put("titreKey", description).put("messageKey", "diagnostic." + type.toLowerCase(java.util.Locale.ROOT))
                .put("referenceObjet", type.equals("DISEASE_ANALYSIS_FAILED") ? null : reference.toString())
                .put("correlationId", reference.toString()).put("parametresJson", details.toString());
        notification.putArray("destinataires").add(owner);
        save(UUID.nameUUIDFromBytes(("notification:" + key).getBytes(StandardCharsets.UTF_8)),
                "ard.notifications", "notification.event", notification.toString());
    }

    private void save(UUID id, String exchange, String key, String payload) {
        database.update("""
                INSERT INTO disease_event_outbox(id, exchange_name, routing_key, payload)
                VALUES (?, ?, ?, ?) ON CONFLICT (id) DO NOTHING
                """, id, exchange, key, payload);
    }
}
