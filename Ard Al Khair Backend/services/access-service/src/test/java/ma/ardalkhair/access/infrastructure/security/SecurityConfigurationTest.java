package ma.ardalkhair.access.infrastructure.security;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import ma.ardalkhair.access.config.SecurityConfiguration;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@TestExecutionListeners(DependencyInjectionTestExecutionListener.class)
@SpringBootTest(classes = SecurityConfigurationTest.SecurityTestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
class SecurityConfigurationTest {

    private static final String ISSUER = "https://issuer.example.test/realms/ard-al-khair";
    private static final String AUDIENCE = "ard-access-service";
    private static final RSAKey TRUSTED_KEY = generateKey();
    private static final RSAKey UNTRUSTED_KEY = generateKey();

    private static HttpServer jwksServer;

    @DynamicPropertySource
    static void publishTestKeys(DynamicPropertyRegistry registry) throws IOException {
        jwksServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] jwks = new JWKSet(TRUSTED_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
        jwksServer.createContext("/jwks", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                exchange.getResponseBody().write(jwks);
            }
        });
        jwksServer.start();
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + jwksServer.getAddress().getPort() + "/jwks");
    }

    @AfterAll
    static void stopTestKeys() {
        if (jwksServer != null) {
            jwksServer.stop(0);
        }
    }

    @LocalServerPort
    int port;

    @Test
    void allowsHealthAndChallengesAnonymousRequests() throws Exception {
        assertResponse("/actuator/health", 200);
        assertResponse("/api/v1/accounts", 401);
        assertResponse("/actuator/prometheus", 401);
    }

    @ParameterizedTest
    @EnumSource(InvalidToken.class)
    void rejectsInvalidToken(InvalidToken scenario) throws Exception {
        Instant now = Instant.now();
        String token = switch (scenario) {
            case MALFORMED -> "malformed-token";
            case SIGNATURE -> sign(UNTRUSTED_KEY, ISSUER, AUDIENCE, now.plusSeconds(300), "metrics");
            case EXPIRATION -> sign(TRUSTED_KEY, ISSUER, AUDIENCE, now.minusSeconds(300), "metrics");
            case ISSUER -> sign(TRUSTED_KEY, ISSUER + "/other", AUDIENCE, now.plusSeconds(300), "metrics");
            case AUDIENCE -> sign(TRUSTED_KEY, ISSUER, "another-service", now.plusSeconds(300), "metrics");
        };
        assertResponse("/actuator/prometheus", 401, token);
    }

    @Test
    void deniesValidTokenWithoutMetricsScope() throws Exception {
        assertResponse("/actuator/prometheus", 403,
                sign(TRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().plusSeconds(300), "profile"));
    }

    @Test
    void servesMetricsForValidTokenWithMetricsScope() throws Exception {
        assertResponse("/actuator/prometheus", 200,
                sign(TRUSTED_KEY, ISSUER, AUDIENCE, Instant.now().plusSeconds(300), "metrics"));
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test-key").generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException("Cannot generate the isolated JWT fixture key", exception);
        }
    }

    private static String sign(RSAKey signer, String issuer, String audience, Instant expiration, String scope)
            throws JOSEException {
        var claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("fixture-subject")
                .audience(audience)
                .expirationTime(Date.from(expiration))
                .claim("scope", scope)
                .build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(TRUSTED_KEY.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(signer));
        return jwt.serialize();
    }

    private enum InvalidToken {
        MALFORMED, SIGNATURE, EXPIRATION, ISSUER, AUDIENCE
    }

    private void assertResponse(String path, int status) throws Exception {
        assertResponse(path, status, null);
    }

    private void assertResponse(String path, int status, String token) throws Exception {
        var url = URI.create("http://127.0.0.1:" + port + path).toURL();
        var connection = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
        connection.setConnectTimeout(5_000);
        connection.setReadTimeout(30_000);
        if (token != null) {
            connection.setRequestProperty("Authorization", "Bearer " + token);
        }
        try {
            assertThat(connection.getResponseCode()).isEqualTo(status);
            if (status == 401) {
                assertThat(connection.getHeaderField("WWW-Authenticate")).matches("Bearer(?: .*)?");
            }
        } finally {
            connection.disconnect();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(SecurityConfiguration.class)
    static class SecurityTestApplication {
    }
}
