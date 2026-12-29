package ma.ardalkhair.configserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "CONFIG_SERVER_USERNAME=fixture-user",
        "CONFIG_SERVER_PASSWORD=fixture-only-password",
        "CONFIG_SERVER_TEST_MARKER=fixture-environment-marker",
        "spring.cloud.config.server.native.search-locations=classpath:/configuration/,classpath:/config-fixtures/"
})
class ConfigServerHttpTest {

    private static final String CREDENTIALS = "fixture-user:fixture-only-password";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @LocalServerPort
    private int port;

    @Test
    void servesSharedAndServiceConfigurationInPrecedenceOrder() throws Exception {
        var response = get("/access-service/default", CREDENTIALS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("server.shutdown", "graceful",
                "spring.lifecycle.timeout-per-shutdown-phase", "25s", "20s");
        assertThat(response.body().indexOf("25s")).isLessThan(response.body().indexOf("20s"));
    }

    @Test
    void appliesRequestedProfileBeforeDefaults() throws Exception {
        var response = get("/api-gateway/test", CREDENTIALS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("5s", "15s");
        assertThat(response.body().indexOf("5s")).isLessThan(response.body().indexOf("15s"));
    }

    @Test
    void supportsMultipleComposeProfiles() throws Exception {
        var response = get("/access-service/docker,cloud", CREDENTIALS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"docker\"", "\"cloud\"", "25s", "20s");
    }

    @Test
    void publishesParcelAndSensorConfigurations() throws Exception {
        assertThat(get("/parcel-service/docker,cloud", CREDENTIALS).statusCode()).isEqualTo(200);
        assertThat(get("/sensor-service/docker,cloud", CREDENTIALS).statusCode()).isEqualTo(200);
    }

    @Test
    void requiresHttpBasicCredentials() throws Exception {
        var response = get("/access-service/default", null);
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(
                value -> assertThat(value).startsWith("Basic "));
        assertThat(get("/access-service/default", "fixture-user:incorrect-password").statusCode()).isEqualTo(401);
    }

    @Test
    void returns404ForUnknownServiceOrProfile() throws Exception {
        assertThat(get("/unknown/default", CREDENTIALS).statusCode()).isEqualTo(404);
        assertThat(get("/access-service/unknown", CREDENTIALS).statusCode()).isEqualTo(404);
    }

    @Test
    void excludesUnknownKeysPlaceholdersAndInvalidValues() throws Exception {
        var response = get("/access-service/dev", CREDENTIALS);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("logging.level.ma.ardalkhair", "INFO");
        assertThat(response.body()).doesNotContain("fixture-only-password", "fixture-environment-marker",
                "fixture-literal-marker", "CONFIG_SERVER_TEST_MARKER", "jdbc.password", "classpath:");
    }

    @Test
    void excludesRawResourcesQueriesAndProtectedActuatorEndpoints() throws Exception {
        for (String path : new String[] {"/internal-config/access-service/dev", "/access-service-dev.yml",
                "/access-service/dev?resolvePlaceholders=true", "/actuator/env", "/decrypt"}) {
            assertThat(get(path, CREDENTIALS).statusCode()).as(path).isEqualTo(403);
        }
    }

    @Test
    void exposesOnlyHealthStatusToUnauthenticatedProbes() throws Exception {
        var response = get("/actuator/health", null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP").doesNotContain("components", "propertySources");
    }

    private HttpResponse<String> get(String path, String credentials) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (credentials != null) {
            request.header("Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
        }
        return HTTP.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
