package ma.ardalkhair.gateway;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.Executors;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.client.discovery.simple.InstanceProperties;
import org.springframework.cloud.client.discovery.simple.reactive.SimpleReactiveDiscoveryProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false",
        "spring.cloud.loadbalancer.cache.enabled=false",
        "spring.cloud.gateway.server.webflux.httpclient.response-timeout=500ms"
})
@Execution(ExecutionMode.SAME_THREAD)
class GatewayHttpTest {
    private static final String ISSUER = "https://issuer.example/realms/ard-al-khair";
    private static final String AUDIENCE = "ard-access-service";
    private static final String ORIGIN = "http://localhost:4200";
    private static final RSAKey TRUSTED_KEY = key();
    private static final RSAKey UNTRUSTED_KEY = key();
    private static final HttpServer DOWNSTREAM = downstream();

    @LocalServerPort
    private int port;

    @Autowired
    private SimpleReactiveDiscoveryProperties discoveryProperties;

    @Autowired
    @Qualifier("domainRouteLocator")
    private RouteLocator domainRoutes;

    @BeforeEach
    void configureAccessServiceInstance() {
        var instance = new InstanceProperties();
        instance.setInstanceId("access-test");
        instance.setServiceId("access-service");
        instance.setHost("127.0.0.1");
        instance.setPort(DOWNSTREAM.getAddress().getPort());
        discoveryProperties.setInstances(Map.of("access-service", java.util.List.of(instance)));
    }

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry properties) {
        var baseUri = "http://127.0.0.1:" + DOWNSTREAM.getAddress().getPort();
        properties.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        properties.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> baseUri + "/jwks");
        properties.add("GATEWAY_NOTIFICATION_URI", () -> baseUri);
        properties.add("GATEWAY_SENSOR_URI", () -> baseUri);
        properties.add("spring.cloud.discovery.client.simple.instances.access-service[0].uri", () -> baseUri);
        properties.add("spring.cloud.discovery.client.simple.instances.irrigation-service[0].uri", () -> baseUri);
    }

    @AfterAll
    static void stopDownstream() {
        DOWNSTREAM.stop(0);
    }

    @Test
    void healthPingDoesNotRequireAuthentication() {
        client().get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void relaysRegistrationAndBearerForAKeycloakUserWithoutAccountClaims() throws Exception {
        var bearer = token(TRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().plusSeconds(300));
        for (var registration : new String[]{"/api/v1/accounts/registration", "/api/v1/accounts/register"}) {
            client().post().uri(registration)
                    .headers(headers -> headers.setBearerAuth(bearer))
                    .header("X-Correlation-ID", "test-correlation")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().valueEquals("X-Correlation-ID", "test-correlation")
                    .expectBody(String.class).isEqualTo("POST " + registration);
        }
    }

    @Test
    void routesIrrigationRequestsToTheDiscoveredService() throws Exception {
        var path = "/api/v1/irrigation/calculations/" + java.util.UUID.randomUUID();
        var previous = discoveryProperties.getInstances("irrigation-service");
        var instance = new InstanceProperties();
        instance.setInstanceId("irrigation-test");
        instance.setServiceId("irrigation-service");
        instance.setHost("127.0.0.1");
        instance.setPort(DOWNSTREAM.getAddress().getPort());
        discoveryProperties.setInstances(Map.of("irrigation-service", java.util.List.of(
                instance)));
        try {
            request(HttpMethod.GET, path).exchange()
                    .expectStatus().isOk()
                    .expectBody(String.class).isEqualTo("GET " + path);
        } finally {
            discoveryProperties.setInstances(Map.of("irrigation-service", previous));
        }
    }

    @Test
    void notificationRoutesRequireAndForwardTheBearer() throws Exception {
        String base = "/api/v1/notifications";
        for (String path : new String[]{base, base + "/unread-count", base + "/" + java.util.UUID.randomUUID() + "/read"}) {
            var method = path.endsWith("/read") ? HttpMethod.PATCH : HttpMethod.GET;
            client().method(method).uri(path).exchange().expectStatus().isUnauthorized();
            request(method, path).exchange().expectStatus().isOk()
                    .expectBody(String.class).isEqualTo(method + " " + path);
        }
    }

    @Test
    void routesSensorMeasurementsWithoutDependingOnEureka() throws Exception {
        var path = "/api/v1/sensors/00000000-0000-0000-0000-000000000001/measurements";
        request(HttpMethod.GET, path).exchange().expectStatus().isOk()
                .expectBody(String.class).isEqualTo("GET " + path);
    }

    @Test
    void broadSensorRouteUsesTheSameDirectServiceAddress() {
        var route = domainRoutes.getRoutes().filter(item -> item.getId().equals("sensor-service")).blockFirst();
        org.junit.jupiter.api.Assertions.assertNotNull(route);
        org.junit.jupiter.api.Assertions.assertEquals("127.0.0.1", route.getUri().getHost());
        org.junit.jupiter.api.Assertions.assertEquals(DOWNSTREAM.getAddress().getPort(), route.getUri().getPort());
    }

    @Test
    void permitsPreflightForDiagnosisReviewAssignment() {
        client().options().uri("/api/v1/disease/predictions/00000000-0000-0000-0000-000000000001/review-assignment")
                .header("Origin", ORIGIN)
                .header("Access-Control-Request-Method", "PUT")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueMatches("Access-Control-Allow-Methods", ".*PUT.*");
    }

    @Test
    void requiresBearerForRegistrationAndAdministration() {
        client().post().uri("/api/v1/accounts/register").exchange().expectStatus().isUnauthorized();
        client().get().uri("/api/v1/accounts").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void rejectsJwtWithInvalidSignature() throws Exception {
        rejects(token(UNTRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().plusSeconds(300)));
    }

    @Test
    void rejectsJwtWithWrongIssuer() throws Exception {
        rejects(token(TRUSTED_KEY, "https://foreign.example", AUDIENCE, Instant.now().plusSeconds(300)));
    }

    @Test
    void rejectsJwtWithWrongAudience() throws Exception {
        rejects(token(TRUSTED_KEY, ISSUER, "other-service", Instant.now().plusSeconds(300)));
    }

    @Test
    void rejectsExpiredJwt() throws Exception {
        rejects(token(TRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().minusSeconds(300)));
    }

    @Test
    void preservesDownstreamAuthorizationDecision() throws Exception {
        request(HttpMethod.GET, "/api/v1/accounts").exchange().expectStatus().isForbidden();
    }

    @Test
    void returnsNotFoundForUnroutedApi() throws Exception {
        request(HttpMethod.GET, "/api/v1/not-installed").exchange().expectStatus().isNotFound();
    }

    @Test
    void deniesTechnicalPathsEvenWithValidBearer() throws Exception {
        for (var path : new String[]{"/eureka/apps", "/actuator/env", "/internal/config",
                "/v3/api-docs", "/swagger-ui/index.html"}) {
            request(HttpMethod.GET, path).exchange().expectStatus().isForbidden();
        }
    }

    @Test
    void acceptsPreflightFromExplicitOriginWithoutBearer() {
        client().options().uri("/api/v1/accounts/me")
                .header(HttpHeaders.ORIGIN, ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN);
    }

    @Test
    void rejectsPreflightFromUnlistedOrigin() {
        client().options().uri("/api/v1/accounts/me")
                .header(HttpHeaders.ORIGIN, "https://unexpected.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange().expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void reportsTimeoutFromDiscoveredInstance() throws Exception {
        request(HttpMethod.GET, "/api/v1/accounts/me/status").exchange().expectStatus().isEqualTo(504);
    }

    @Test
    void reportsBrokenConnectionFromDiscoveredInstance() throws Exception {
        request(HttpMethod.GET, "/api/v1/accounts/me/sessions").exchange().expectStatus().isEqualTo(502);
    }

    @Test
    void reportsNoAvailableAccessServiceInstance() throws Exception {
        var previous = discoveryProperties.getInstances("access-service");
        discoveryProperties.setInstances(Map.of());
        try {
            request(HttpMethod.GET, "/api/v1/accounts/me").exchange().expectStatus().isEqualTo(503);
        } finally {
            discoveryProperties.setInstances(Map.of("access-service", previous));
        }
    }

    @Test
    void rejectsJwtWithoutExpiry() throws Exception {
        rejects(token(TRUSTED_KEY, ISSUER, AUDIENCE, null));
    }

    private WebTestClient client() {
        return WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build();
    }

    private WebTestClient.RequestHeadersSpec<?> request(HttpMethod method, String path) throws JOSEException {
        var bearer = token(TRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().plusSeconds(300));
        return client().method(method).uri(path).headers(headers -> headers.setBearerAuth(bearer));
    }

    private void rejects(String bearer) {
        client().get().uri("/api/v1/accounts/me").headers(headers -> headers.setBearerAuth(bearer))
                .exchange().expectStatus().isUnauthorized();
    }

    private static String token(RSAKey key, String issuer, String audience, Instant expiry) throws JOSEException {
        var claims = new JWTClaimsSet.Builder().subject("keycloak-user").issuer(issuer).audience(audience)
                .expirationTime(expiry == null ? null : Date.from(expiry)).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("gateway-test").build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static RSAKey key() {
        try {
            return new RSAKeyGenerator(2048).keyID("gateway-test").generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static HttpServer downstream() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "application/json");
                respond(exchange, 200, new JWKSet(TRUSTED_KEY.toPublicJWK()).toString());
            });
            server.createContext("/api/v1/accounts", exchange -> {
                var path = exchange.getRequestURI().getPath();
                if (path.equals("/api/v1/accounts/me/status")) {
                    try {
                        Thread.sleep(2000);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                    } finally {
                        exchange.close();
                    }
                    return;
                }
                if (path.equals("/api/v1/accounts/me/sessions")) {
                    exchange.close();
                    return;
                }
                if (path.equals("/api/v1/accounts")) {
                    respond(exchange, 403, "Downstream authorization denied");
                    return;
                }
                var authorization = exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                var correlationId = exchange.getRequestHeaders().getFirst("X-Correlation-ID");
                if (authorization == null || !authorization.startsWith("Bearer ") || correlationId == null) {
                    respond(exchange, 400, "Missing forwarded request headers");
                    return;
                }
                exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "text/plain");
                respond(exchange, 200, exchange.getRequestMethod() + " " + path);
            });
            com.sun.net.httpserver.HttpHandler authenticated = exchange -> {
                var path = exchange.getRequestURI().getPath();
                var authorization = exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                if (authorization == null || !authorization.startsWith("Bearer ")) {
                    respond(exchange, 400, "Missing forwarded authorization");
                    return;
                }
                respond(exchange, 200, exchange.getRequestMethod() + " " + path);
            };
            server.createContext("/api/v1/irrigation", authenticated);
            server.createContext("/api/v1/notifications", authenticated);
            server.createContext("/api/v1/sensors", authenticated);
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        var bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try (exchange) {
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
