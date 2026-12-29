package ma.ardalkhair.parcel.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.format.DateTimeFormatter;

import ma.ardalkhair.parcel.entities.ParcelleEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class ParcelInsightsService {
    private final ParcelService parcels;
    private final JdbcClient jdbc;
    private final ObjectMapper json;
    private final RestClient http;
    private final URI cropEngine;
    private final URI singleRunForecastEndpoint;

    public ParcelInsightsService(ParcelService parcels, JdbcClient jdbc, ObjectMapper json,
            @Value("${CROP_ENGINE_URL:http://localhost:8010}") URI cropEngine,
            @Value("${WEATHER_FORECAST_URL:https://single-runs-api.open-meteo.com/v1/forecast}") URI forecastEndpoint) {
        this.parcels = parcels;
        this.jdbc = jdbc;
        this.json = json;
        this.cropEngine = cropEngine.resolve("/evaluate");
        this.singleRunForecastEndpoint = forecastEndpoint;
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public CropRecord evaluate(String owner, UUID id, CropEvaluation evaluation) {
        var parcel = locatedParcel(owner, id);
        if (!evaluation.parcelleAuMaroc()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "La parcelle doit être située au Maroc.");
        }
        var payload = new LinkedHashMap<String, Object>();
        payload.put("parcelle", Map.of("id", id.toString(), "pays", "MA",
                "latitude", parcel.getLatitude(), "longitude", parcel.getLongitude()));
        payload.put("climat", evaluation.climat());
        payload.put("sol", evaluation.sol());
        payload.put("eau", evaluation.eau());
        String parameters = json.writeValueAsString(payload);
        byte[] body = parameters.getBytes(StandardCharsets.UTF_8);
        if (body.length > 16_384) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Dossier agronomique trop volumineux.");
        }
        JsonNode result;
        try {
            result = http.post().uri(cropEngine).contentType(MediaType.APPLICATION_JSON)
                    .contentLength(body.length).body(body).retrieve().body(JsonNode.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Moteur agronomique indisponible.");
        }
        if (result == null || !result.path("statut").isTextual()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Résultat agronomique inexploitable.");
        }
        if ("entree_invalide".equals(result.path("statut").asString())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Données agronomiques invalides.");
        }
        return jdbc.sql("""
                INSERT INTO crop_recommendation (id, parcel_id, owner_subject, parameters, result)
                SELECT :evaluationId, id, owner_subject, CAST(:parameters AS jsonb), CAST(:result AS jsonb)
                FROM parcel
                WHERE id = :parcel AND owner_subject = :owner AND version = :version
                RETURNING created_at, result
                """).param("evaluationId", UUID.randomUUID()).param("parcel", id).param("owner", owner)
                .param("version", parcel.getVersion()).param("parameters", parameters)
                .param("result", json.writeValueAsString(result))
                .query((row, index) -> new CropRecord(row.getObject("created_at", OffsetDateTime.class).toInstant(),
                        json.readTree(row.getString("result"))))
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "La parcelle a changé pendant le calcul."));
    }

    public List<CropRecord> recommendations(String owner, UUID id) {
        parcels.consulter(owner, id);
        return jdbc.sql("""
                SELECT created_at, result FROM crop_recommendation
                WHERE parcel_id = :parcel AND owner_subject = :owner
                ORDER BY created_at DESC, id DESC LIMIT 20
                """).param("parcel", id).param("owner", owner)
                .query((row, index) -> new CropRecord(row.getObject("created_at", OffsetDateTime.class).toInstant(),
                        json.readTree(row.getString("result"))))
                .list();
    }

    public Map<String, Object> weather(String owner, UUID id) {
        var parcel = locatedParcel(owner, id);
        Instant requestedAt = Instant.now();
        Instant issueAt = latestScheduledCycle(requestedAt);
        if (Duration.between(issueAt, requestedAt).compareTo(Duration.ofHours(6)) > 0) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Aucun cycle météo explicite ne respecte la fenêtre de fraîcheur de six heures.");
        }
        JsonNode data = fetchForecastCycle(parcel, issueAt);
        if (data == null) {
            issueAt = issueAt.minus(Duration.ofHours(6));
            data = fetchForecastCycle(parcel, issueAt);
        }
        if (data == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Source météo indisponible.");
        }
        Instant retrievedAt = Instant.now();
        JsonNode hourly = data == null ? null : data.path("hourly");
        if (data == null || !data.path("timezone").isTextual()
                || !List.of("UTC", "GMT").contains(data.path("timezone").asText())
                || data.path("utc_offset_seconds").asInt(Integer.MIN_VALUE) != 0
                || !hourly.path("time").isArray() || hourly.path("time").isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Réponse météo inexploitable.");
        }
        return Map.of("source", "Open-Meteo Single Runs / ECMWF IFS",
                "model", "ecmwf_ifs", "issueAt", issueAt, "retrievedAt", retrievedAt, "data", data);
    }

    private JsonNode fetchForecastCycle(ParcelleEntity parcel, Instant issueAt) {
        URI query = UriComponentsBuilder.fromUri(singleRunForecastEndpoint)
                .queryParam("latitude", parcel.getLatitude())
                .queryParam("longitude", parcel.getLongitude())
                .queryParam("run", DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
                        .withZone(ZoneOffset.UTC).format(issueAt))
                .queryParam("models", "ecmwf_ifs")
                .queryParam("timezone", "UTC")
                .queryParam("timeformat", "iso8601")
                .queryParam("wind_speed_unit", "ms")
                .queryParam("forecast_days", 4)
                .queryParam("hourly", "temperature_2m,relative_humidity_2m,wind_speed_10m,shortwave_radiation,precipitation,et0_fao_evapotranspiration")
                .build().toUri();
        try {
            return http.get().uri(query).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 400) {
                return null;
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Source météo indisponible.");
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Source météo indisponible.");
        }
    }

    private static Instant latestScheduledCycle(Instant now) {
        LocalDateTime utc = LocalDateTime.ofInstant(now, ZoneOffset.UTC);
        int cycleHour = (utc.getHour() / 6) * 6;
        return utc.withHour(cycleHour).withMinute(0).withSecond(0).withNano(0).toInstant(ZoneOffset.UTC);
    }

    private ParcelleEntity locatedParcel(String owner, UUID id) {
        var parcel = parcels.consulter(owner, id);
        if (parcel.getLatitude() == null || parcel.getLongitude() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Renseignez les coordonnées de la parcelle.");
        }
        return parcel;
    }

    public record CropEvaluation(boolean parcelleAuMaroc, Map<String, Object> climat, Map<String, Object> sol, Map<String, Object> eau) {}
    public record CropRecord(Instant createdAt, JsonNode result) {}
}
