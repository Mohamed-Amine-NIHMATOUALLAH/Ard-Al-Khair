package ma.ardalkhair.sensor.messaging;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutboxEventTest {
    @Test
    void keepsEventEnvelopeAndCanBePublished() {
        var now = Instant.parse("2026-12-12T13:00:00Z");
        var event = new OutboxEvent(UUID.randomUUID(), "SENSOR_CREATED", UUID.randomUUID(),
                "owner-1", "{\"eventType\":\"SENSOR_CREATED\"}", now);

        assertEquals("SENSOR_CREATED", event.getEventType());
        assertEquals("owner-1", event.getUserSubject());
        assertEquals(0, event.getAttempts());
        event.markPublished(now.plusSeconds(1));
        assertNotNull(event.getPublishedAt());
    }

    @Test
    void schedulesRetryAndKeepsFailureReason() {
        var now = Instant.parse("2026-12-12T13:00:00Z");
        var event = new OutboxEvent(UUID.randomUUID(), "SENSOR_MEASUREMENT_CREATED", UUID.randomUUID(),
                "owner-1", "{}", now);

        event.recordFailure("broker unavailable", now.plusSeconds(2));

        assertEquals(1, event.getAttempts());
        assertEquals("broker unavailable", event.getLastError());
        assertEquals(now.plusSeconds(2), event.getAvailableAt());
    }
}
