package ma.ardalkhair.disease.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import ma.ardalkhair.disease.domain.DiseasePrediction;
import ma.ardalkhair.disease.domain.DiseasePredictionRepository;
import ma.ardalkhair.disease.domain.DiseasePredictionSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DiseasePredictionService {
    static final String MODEL = "V7.6-E3";
    private static final Logger log = LoggerFactory.getLogger(DiseasePredictionService.class);
    private final DiseasePredictionRepository repository;
    private final RestClient ai;
    private final RestClient parcels;
    private final DiagnosticEvents events;
    private final ObjectMapper mapper;

    public DiseasePredictionService(DiseasePredictionRepository repository, DiagnosticEvents events, ObjectMapper mapper,
            @Value("${disease.ai.base-url:http://disease-ai-service:8001}") String aiUrl,
            @Value("${disease.parcels.base-url:http://parcel-service:8082}") String parcelUrl) {
        this.repository = repository;
        this.events = events;
        this.mapper = mapper;
        this.ai = client(aiUrl, 35);
        this.parcels = client(parcelUrl, 5);
    }

    private static RestClient client(String base, int seconds) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(seconds));
        return RestClient.builder().baseUrl(base).requestFactory(factory).build();
    }

    @Transactional(noRollbackFor = InferenceFailed.class)
    public DiseasePrediction predict(Jwt jwt, byte[] image, String filename, MediaType mediaType, String culture, UUID parcelId) {
        String subject = jwt.getSubject();
        Parcel parcel = verifyParcel(jwt, parcelId);
        var part = new ByteArrayResource(image) {
            @Override public String getFilename() { return filename; }
        };
        var headers = new HttpHeaders();
        headers.setContentType(mediaType);
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("image", new HttpEntity<>(part, headers));
        form.add("model_version", MODEL);
        if (culture != null && !culture.isBlank()) form.add("culture", culture.trim());

        JsonNode result;
        try {
            String response = ai.post().uri("/api/v1/predict").contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form).retrieve().body(String.class);
            result = mapper.readTree(response);
            if (result == null || !result.isObject() || !MODEL.equals(result.path("version_modele").asText())
                    || !result.path("abstention").isBoolean() || !result.path("resultats_secondaires").isArray()) {
                throw new IllegalStateException("Contrat de prédiction inattendu");
            }
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            boolean invalidImage = status == 413 || status == 415 || status == 422;
            log.warn("Disease AI returned HTTP status {}", status);
            events.record("DISEASE_ANALYSIS_FAILED", subject, subject, UUID.randomUUID(),
                    parcelId.toString(), parcel.nom(), "FAILED", "Analyse de l’image échouée", null);
            if (invalidImage) throw new InferenceFailed(true);
            throw new InferenceFailed(HttpStatus.BAD_GATEWAY,
                    "Le service de diagnostic IA a répondu avec HTTP " + status);
        } catch (RestClientException | IOException | IllegalStateException error) {
            log.error("Disease AI inference failed ({})", error.getClass().getSimpleName());
            events.record("DISEASE_ANALYSIS_FAILED", subject, subject, UUID.randomUUID(),
                    parcelId.toString(), parcel.nom(), "FAILED", "Analyse de l’image échouée", null);
            throw new InferenceFailed(HttpStatus.BAD_GATEWAY,
                    "Le service de diagnostic IA est indisponible ou a renvoyé une réponse invalide");
        }

        String resolved = result.path("culture").asText(null);
        var prediction = new DiseasePrediction(subject, resolved == null ? culture : resolved, null,
                parcelId.toString(), result.toString(), image, filename, mediaType.toString());
        prediction.setParcelName(parcel.nom());
        repository.save(prediction);
        record(prediction, "DISEASE_PREDICTION", subject, "COMPLETED", "Diagnostic IA terminé", null);
        if (result.path("abstention").asBoolean()) {
            record(prediction, "DISEASE_ABSTENTION", subject, "ABSTAINED", "Abstention du modèle", null);
        } else {
            var principal = result.path("resultat_principal");
            if (diseased(principal)) {
                record(prediction, "DISEASE_DETECTED", subject, "MODEL_DETECTION", "Maladie détectée par le modèle",
                        principal.path("maladie").asText());
            }
        }
        if (result.path("verification_humaine_requise").asBoolean() || result.path("abstention").asBoolean()) {
            record(prediction, "DISEASE_REVIEW_REQUIRED", subject, "PENDING", "Validation humaine requise", null);
        }
        return prediction;
    }

    private static final String SHARED_ADVISOR_QUEUE = "conseiller.demo@ardalkhair.local";

    public List<DiseasePredictionSummary> list(Jwt jwt, boolean assigned) {
        if (!assigned) return repository.findTop50ProjectedByUserSubjectOrderByCreatedAtDesc(jwt.getSubject());
        String email = AdvisorAccess.verifiedEmail(jwt);
        if (email == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return repository.findTop50ProjectedByReviewEmailInOrderByCreatedAtDesc(List.of(email, SHARED_ADVISOR_QUEUE));
    }

    public DiseasePrediction read(Jwt jwt, UUID id) {
        return repository.findById(id)
                .filter(p -> owns(jwt, p) || canReview(jwt, p)).orElseThrow(DiseasePredictionService::missing);
    }

    public DiseasePrediction readOwned(Jwt jwt, UUID id) {
        return repository.findByIdAndUserSubject(id, jwt.getSubject()).orElseThrow(DiseasePredictionService::missing);
    }

    public boolean owns(Jwt jwt, DiseasePrediction prediction) {
        return prediction.getUserSubject().equals(jwt.getSubject());
    }

    public boolean canReview(Jwt jwt, DiseasePrediction prediction) {
        String email = AdvisorAccess.verifiedEmail(jwt);
        boolean emailMatches = email != null && (email.equals(prediction.getReviewEmail())
                || SHARED_ADVISOR_QUEUE.equals(prediction.getReviewEmail()));
        return !owns(jwt, prediction) && emailMatches
                && (prediction.getReviewedBy() == null || jwt.getSubject().equals(prediction.getReviewedBy()));
    }

    @Transactional
    public DiseasePrediction refer(Jwt jwt, UUID id, String email) {
        var prediction = repository.lockById(id).filter(p -> owns(jwt, p)).orElseThrow(DiseasePredictionService::missing);
        if (prediction.getHumanDecision() != null) throw decided();
        prediction.referTo(email.trim().toLowerCase(Locale.ROOT));
        return prediction;
    }

    @Transactional
    public DiseasePrediction confirm(Jwt jwt, UUID id, boolean confirmed, String classification, String note) {
        if (AdvisorAccess.verifiedEmail(jwt) == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (note == null || note.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une explication est obligatoire.");
        }
        var prediction = repository.lockById(id).filter(p -> canReview(jwt, p)).orElseThrow(DiseasePredictionService::missing);
        if (prediction.getHumanDecision() != null) throw decided();
        JsonNode selected = confirmed ? hypothesis(prediction, classification) : null;
        prediction.decide(jwt.getSubject(), confirmed, classification, note == null ? null : note.trim());
        String disease = selected == null ? null : selected.path("maladie").asText(null);
        record(prediction, confirmed ? "DISEASE_CONFIRMED" : "DISEASE_REJECTED", jwt.getSubject(),
                prediction.getHumanDecision(), confirmed ? "Diagnostic confirmé par le conseiller" : "Diagnostic rejeté par le conseiller", disease);
        if (selected != null && diseased(selected)) {
            record(prediction, "DISEASE_DETECTED", jwt.getSubject(), "CONFIRMED", "Maladie confirmée par le conseiller", disease);
        }
        return prediction;
    }

    private JsonNode hypothesis(DiseasePrediction prediction, String classification) {
        try {
            var result = mapper.readTree(prediction.getResultJson());
            if (result.path("abstention").asBoolean()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Le modèle s’est abstenu ; son résultat ne peut pas être confirmé.");
            }
            var primary = result.path("resultat_principal");
            if (classification == null || classification.isBlank()) {
                if (primary.isObject()) return primary;
                var secondary = result.path("resultats_secondaires");
                if (secondary.isArray() && !secondary.isEmpty()) return secondary.get(0);
            }
            if (classification != null && classification.equals(primary.path("classe").asText())) return primary;
            for (JsonNode item : result.path("resultats_secondaires")) {
                if (classification != null && classification.equals(item.path("classe").asText())) return item;
            }
        } catch (java.io.IOException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Résultat du modèle illisible");
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choisissez une hypothèse proposée par le modèle");
    }

    private void record(DiseasePrediction prediction, String type, String actor, String status, String title, String disease) {
        events.record(type, prediction.getUserSubject(), actor, prediction.getId(),
                prediction.getParcelId(), prediction.getParcelName(), status, title, disease);
    }

    private static boolean diseased(JsonNode item) {
        String classification = item.path("classe").asText("").toLowerCase(Locale.ROOT);
        return !classification.isBlank() && !classification.endsWith("___healthy");
    }

    private Parcel verifyParcel(Jwt jwt, UUID id) {
        try {
            var parcel = parcels.get().uri("/api/v1/parcels/{id}", id)
                    .headers(headers -> headers.setBearerAuth(jwt.getTokenValue())).retrieve().body(Parcel.class);
            if (parcel == null || !id.equals(parcel.id()) || parcel.nom() == null || parcel.nom().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse du service Parcelles invalide");
            }
            return parcel;
        } catch (RestClientResponseException error) {
            if (error.getStatusCode() == HttpStatus.NOT_FOUND || error.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable pour ce compte");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service Parcelles indisponible");
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service Parcelles indisponible");
        }
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Diagnostic introuvable");
    }

    private static ResponseStatusException decided() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "La décision humaine est déjà enregistrée");
    }

    private record Parcel(UUID id, String nom) {}
    static final class InferenceFailed extends ResponseStatusException {
        InferenceFailed(boolean invalidImage) {
            super(invalidImage ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.BAD_GATEWAY,
                    invalidImage ? "Le modèle n’a pas pu lire cette image" : "Le service de diagnostic IA est indisponible");
        }

        InferenceFailed(HttpStatus status, String reason) {
            super(status, reason);
        }
    }
}
