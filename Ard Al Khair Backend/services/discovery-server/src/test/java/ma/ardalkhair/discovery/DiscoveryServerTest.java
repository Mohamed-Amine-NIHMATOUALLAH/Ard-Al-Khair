package ma.ardalkhair.discovery;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "EUREKA_USERNAME=discovery-test",
        "EUREKA_PASSWORD=discovery-test-password",
        "EUREKA_HOSTNAME=localhost",
        "SERVER_ADDRESS=127.0.0.1",
        "eureka.client.service-url.defaultZone=http://localhost:8761/eureka/",
        "eureka.instance.non-secure-port=8761",
        "eureka.server.use-read-only-response-cache=false"
})
class DiscoveryServerTest {

    private static final String INSTANCE_PATH = "/eureka/apps/PROBE-SERVICE/probe-1";
    private static final String AUTHORIZATION = basic("discovery-test:discovery-test-password");
    private static final String INSTANCE = """
            {"instance":{
                "instanceId":"probe-1",
                "hostName":"probe.internal",
                "app":"PROBE-SERVICE",
                "ipAddr":"127.0.0.1",
                "vipAddress":"probe-service",
                "status":"UP",
                "port":{"$":8081,"@enabled":"true"},
                "dataCenterInfo":{"@class":"com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo","name":"MyOwn"}
            }}
            """;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @LocalServerPort
    private int port;

    @BeforeEach
    void awaitRegistryReadiness() throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        int status = request("GET", "/actuator/health/readiness", null, "").statusCode();
        while (status == 503 && System.nanoTime() < deadline) {
            Thread.sleep(100);
            status = request("GET", "/actuator/health/readiness", null, "").statusCode();
        }
        assertThat(status).isEqualTo(200);
    }

    @Test
    void exposesOnlyMinimalHealthInformationWithoutAuthentication() throws Exception {
        assertThat(request("GET", "/actuator/health/readiness", null, "").statusCode()).isEqualTo(200);
        HttpResponse<String> response = request("GET", "/actuator/health", null, "");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"").doesNotContain("\"components\"", "\"details\"");
        assertThat(request("GET", "/actuator/env", AUTHORIZATION, "").statusCode()).isEqualTo(403);
    }

    @Test
    void protectsTheDashboard() throws Exception {
        assertThat(request("GET", "/", null, "").statusCode()).isEqualTo(401);
        assertThat(request("GET", "/", AUTHORIZATION, "").statusCode()).isEqualTo(200);
        assertThat(request("POST", "/", AUTHORIZATION, "").statusCode()).isEqualTo(403);
    }

    @Test
    void protectsRegistryReadsAndWrites() throws Exception {
        assertThat(request("GET", "/eureka/apps", null, "").statusCode()).isEqualTo(401);
        assertThat(request("GET", "/eureka/apps", basic("discovery-test:bad"), "").statusCode()).isEqualTo(401);
        assertThat(request("POST", "/eureka/apps/PROBE-SERVICE", null, INSTANCE).statusCode()).isEqualTo(401);
        assertThat(request("GET", "/eureka/apps", AUTHORIZATION, "").statusCode()).isEqualTo(200);
        assertThat(request("POST", "/eureka/peerreplication/batch", AUTHORIZATION, "{}").statusCode())
                .isEqualTo(403);
    }

    @Test
    void registersDiscoversRenewsAndCancelsAnInstance() throws Exception {
        assertThat(request("POST", "/eureka/apps/PROBE-SERVICE", AUTHORIZATION, INSTANCE).statusCode())
                .isEqualTo(204);
        try {
            HttpResponse<String> discovered = request("GET", "/eureka/apps/PROBE-SERVICE", AUTHORIZATION, "");
            assertThat(discovered.statusCode()).isEqualTo(200);
            assertThat(discovered.body()).contains("probe-1", "probe.internal", "\"UP\"");
            assertThat(request("PUT", INSTANCE_PATH, AUTHORIZATION, "").statusCode()).isEqualTo(200);

            assertThat(request("PUT", INSTANCE_PATH + "/status?value=OUT_OF_SERVICE", AUTHORIZATION, "")
                    .statusCode()).isEqualTo(200);
            assertThat(request("GET", INSTANCE_PATH, AUTHORIZATION, "").body()).contains("OUT_OF_SERVICE");
        } finally {
            assertThat(request("DELETE", INSTANCE_PATH, AUTHORIZATION, "").statusCode()).isEqualTo(200);
        }

        assertThat(request("GET", INSTANCE_PATH, AUTHORIZATION, "").statusCode()).isEqualTo(404);
        assertThat(request("PUT", INSTANCE_PATH, AUTHORIZATION, "").statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> request(String method, String path, String authorization, String body)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(8));
        if (authorization != null) {
            request.header("Authorization", authorization);
        }

        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.noBody();
        if (!body.isEmpty()) {
            request.header("Content-Type", "application/json");
            publisher = HttpRequest.BodyPublishers.ofString(body);
        }
        return http.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String credentials) {
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
