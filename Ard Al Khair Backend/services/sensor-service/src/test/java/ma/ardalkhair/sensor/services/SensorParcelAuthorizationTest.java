package ma.ardalkhair.sensor.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class SensorParcelAuthorizationTest {
    private HttpServer server;
    private SensorParcelAuthorization authorization;
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private final AtomicReference<String> bearer = new AtomicReference<>();
    private final UUID parcelId = UUID.randomUUID();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/parcels/", exchange -> {
            bearer.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = ("{\"id\":\"" + parcelId + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        authorization = new SensorParcelAuthorization("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() { server.stop(0); }

    @Test
    void requiresAuthenticationBeforeCallingParcelService() {
        var error = assertThrows(ResponseStatusException.class, () -> authorization.assertOwned(parcelId, null));
        assertEquals(401, error.getStatusCode().value());
    }

    @Test
    void forwardsTokenAndAcceptsOwnedParcel() {
        authorization.assertOwned(parcelId, token());
        assertEquals("Bearer test-token", bearer.get());
    }

    @Test
    void hidesOtherUsersParcel() {
        status.set(403);
        var error = assertThrows(ResponseStatusException.class, () -> authorization.assertOwned(parcelId, token()));
        assertEquals(404, error.getStatusCode().value());
    }

    private Jwt token() {
        return new Jwt("test-token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"), Map.of("sub", "farmer-a"));
    }
}
