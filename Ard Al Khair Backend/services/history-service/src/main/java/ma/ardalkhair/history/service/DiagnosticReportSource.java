package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DiagnosticReportSource {
    private final RestClient disease;
    private final ObjectMapper mapper;

    public DiagnosticReportSource(ObjectMapper mapper,
            @Value("${HISTORY_DISEASE_URL:http://localhost:8087}") String baseUrl) {
        this.mapper = mapper;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        disease = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public JsonNode load(Jwt jwt, String request) {
        UUID id;
        try {
            id = UUID.fromString(mapper.readTree(request).path("diagnosticId").asText());
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Diagnostic requis pour ce rapport");
        }
        try {
            String response = disease.get().uri("/api/v1/disease/predictions/{id}/report-data", id)
                    .headers(headers -> headers.setBearerAuth(jwt.getTokenValue())).retrieve().body(String.class);
            JsonNode diagnostic = mapper.readTree(response);
            if (diagnostic == null || !id.toString().equals(diagnostic.path("record").path("id").asText())
                    || !diagnostic.path("prediction").isObject()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Données du diagnostic incomplètes");
            }
            return diagnostic;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode() == HttpStatus.NOT_FOUND || error.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Diagnostic introuvable pour ce compte");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Impossible de récupérer le diagnostic");
        } catch (RestClientException | java.io.IOException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Impossible de récupérer le diagnostic");
        }
    }
}
