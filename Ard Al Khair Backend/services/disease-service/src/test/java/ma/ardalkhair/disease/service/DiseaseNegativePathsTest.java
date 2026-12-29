package ma.ardalkhair.disease.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.disease.domain.DiseasePrediction;
import ma.ardalkhair.disease.domain.DiseasePredictionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DiseaseNegativePathsTest {
    private final DiseasePredictionRepository repository = mock(DiseasePredictionRepository.class);
    private final DiagnosticEvents events = mock(DiagnosticEvents.class);
    private final String owner = UUID.randomUUID().toString();
    private final String advisor = UUID.randomUUID().toString();
    private final UUID parcel = UUID.randomUUID();

    @ParameterizedTest
    @ValueSource(strings = {"DISEASE_ANALYSIS_FAILED", "DISEASE_REJECTED"})
    void recordsBothHistoryAndOwnerNotificationInOutbox(String type) throws Exception {
        var database = mock(JdbcTemplate.class);
        var mapper = new ObjectMapper();
        var reference = UUID.randomUUID();
        new DiagnosticEvents(database, mapper).record(type, owner, advisor, reference,
                parcel.toString(), "Parcelle de test", "Statut de test", "Activité de test", null);
        var exchange = ArgumentCaptor.forClass(String.class);
        var routing = ArgumentCaptor.forClass(String.class);
        var payload = ArgumentCaptor.forClass(String.class);
        verify(database, times(2)).update(anyString(), any(UUID.class), exchange.capture(), routing.capture(), payload.capture());
        assertThat(exchange.getAllValues()).containsExactly("ard.history", "ard.notifications");
        assertThat(routing.getAllValues()).containsExactly("history.event", "notification.event");
        var history = mapper.readTree(payload.getAllValues().getFirst());
        var notification = mapper.readTree(payload.getAllValues().getLast());
        assertThat(history.path("eventType").asText()).isEqualTo(type);
        assertThat(history.path("userSubject").asText()).isEqualTo(owner);
        assertThat(notification.path("typeEvenement").asText()).isEqualTo(type);
        assertThat(notification.path("destinataires").size()).isEqualTo(1);
        assertThat(notification.path("destinataires").get(0).asText()).isEqualTo(owner);
    }

    @ParameterizedTest
    @CsvSource({"404,502", "413,422", "415,422", "422,422"})
    void inferenceHttpErrorsAreClassifiedAndRecordedWithoutSavingPrediction(int aiStatus, int expectedStatus) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/parcels/" + parcel, exchange -> {
            var body = ("{\"id\":\"" + parcel + "\",\"nom\":\"Parcelle de test\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.createContext("/api/v1/predict", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(aiStatus, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            var service = new DiseasePredictionService(repository, events, new ObjectMapper(), url, url);
            var farmer = Jwt.withTokenValue("test").header("alg", "RS256").subject(owner).build();
            assertThatThrownBy(() -> service.predict(farmer, new byte[]{1}, "invalide.jpg", MediaType.IMAGE_JPEG, "Potato", parcel))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            problem -> assertThat(problem.getStatusCode().value()).isEqualTo(expectedStatus));
            verifyNoInteractions(repository);
            verify(events).record(eq("DISEASE_ANALYSIS_FAILED"), eq(owner), eq(owner), any(UUID.class),
                    eq(parcel.toString()), eq("Parcelle de test"), eq("FAILED"), anyString(), isNull());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void assignedAdvisorCanRejectWithoutChangingModelOutput() {
        String model = "{\"abstention\":true,\"resultats_secondaires\":[]}";
        var prediction = new DiseasePrediction(owner, "Potato", null, parcel.toString(), model, null, null, null);
        prediction.setParcelName("Parcelle de test");
        prediction.referTo("advisor@example.test");
        when(repository.lockById(prediction.getId())).thenReturn(Optional.of(prediction));
        var counselor = Jwt.withTokenValue("test").header("alg", "RS256").subject(advisor)
                .claim("realm_access", Map.of("roles", List.of("CONSEILLER_AGRICOLE")))
                .claim("email", "advisor@example.test").claim("email_verified", true).build();
        var service = new DiseasePredictionService(repository, events, new ObjectMapper(), "http://localhost", "http://localhost");

        var rejected = service.confirm(counselor, prediction.getId(), false, null, "À revoir");

        assertThat(rejected.getHumanDecision()).isEqualTo("REJECTED");
        assertThat(rejected.getReviewedBy()).isEqualTo(advisor);
        assertThat(rejected.getResultJson()).isEqualTo(model);
        verify(events).record("DISEASE_REJECTED", owner, advisor, prediction.getId(), parcel.toString(),
                "Parcelle de test", "REJECTED", "Diagnostic rejeté par le conseiller", null);
        verifyNoMoreInteractions(events);
    }

    @Test
    void assignedAdvisorCanReadDiagnosticForReport() {
        var prediction = new DiseasePrediction(owner, "Potato", null, parcel.toString(),
                "{\"abstention\":true,\"resultats_secondaires\":[]}", null, null, null);
        prediction.referTo("advisor@example.test");
        when(repository.findById(prediction.getId())).thenReturn(Optional.of(prediction));
        var counselor = Jwt.withTokenValue("test").header("alg", "RS256").subject(advisor)
                .claim("realm_access", Map.of("roles", List.of("CONSEILLER_AGRICOLE")))
                .claim("email", "advisor@example.test").claim("email_verified", true).build();
        var service = new DiseasePredictionService(repository, events, new ObjectMapper(), "http://localhost", "http://localhost");

        assertThat(service.read(counselor, prediction.getId())).isSameAs(prediction);
    }

    @Test
    void advisorCannotConfirmScientificAbstentionOrOmitExplanation() {
        String model = "{\"abstention\":true,\"resultat_principal\":{\"classe\":\"Tomato___Late_blight\"},\"resultats_secondaires\":[]}";
        var prediction = new DiseasePrediction(owner, "Tomato", null, parcel.toString(), model, null, null, null);
        prediction.referTo("advisor@example.test");
        when(repository.lockById(prediction.getId())).thenReturn(Optional.of(prediction));
        var counselor = Jwt.withTokenValue("test").header("alg", "RS256").subject(advisor)
                .claim("realm_access", Map.of("roles", List.of("CONSEILLER_AGRICOLE")))
                .claim("email", "advisor@example.test").claim("email_verified", true).build();
        var service = new DiseasePredictionService(repository, events, new ObjectMapper(), "http://localhost", "http://localhost");

        assertThatThrownBy(() -> service.confirm(counselor, prediction.getId(), true, "Tomato___Late_blight", "À confirmer"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        problem -> assertThat(problem.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThatThrownBy(() -> service.confirm(counselor, prediction.getId(), false, null, " "))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        problem -> assertThat(problem.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThat(prediction.getHumanDecision()).isNull();
    }
}
