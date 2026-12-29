package ma.ardalkhair.irrigation.clients;

import ma.ardalkhair.irrigation.exceptions.IrrigationUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
public class HttpSensorDataClient {
    private final RestClient restClient;

    public HttpSensorDataClient(@Value("${ard.irrigation.sensor-service-url:http://sensor-service:8083}") String baseUrl) {
        restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public JsonNode getLatestQualifiedMoisture(UUID parcelId, Instant calculationAt, Jwt userToken) {
        try {
            JsonNode sensors = restClient.get()
                    .uri("/api/v1/sensors")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken.getTokenValue())
                    .retrieve()
                    .body(JsonNode.class);
            if (sensors == null || !sensors.isArray()) return null;
            for (JsonNode sensor : sensors) {
                if (!sensor.path("actif").asBoolean(false)
                        || !parcelId.toString().equals(sensor.path("parcelleId").asString())
                        || !sensor.path("type").asText("").toLowerCase().contains("moisture")
                        || !"m3/m3".equalsIgnoreCase(sensor.path("unite").asText(""))) continue;
                JsonNode measurements = restClient.get()
                        .uri("/api/v1/sensors/{id}/measurements", sensor.path("id").asText())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken.getTokenValue())
                        .retrieve()
                        .body(JsonNode.class);
                if (measurements == null || !measurements.isArray()) continue;
                for (JsonNode measurement : measurements) {
                    Instant measuredAt = Instant.parse(measurement.path("mesureeLe").asText());
                    if (Duration.between(measuredAt, calculationAt).toHours() > 168
                            || measuredAt.isAfter(calculationAt)) continue;
                    double value = measurement.path("valeur").asDouble(Double.NaN);
                    if (!Double.isFinite(value) || value < 0 || value > 1) continue;
                    return measurement;
                }
            }
            return null;
        } catch (RestClientResponseException exception) {
            throw new IrrigationUnavailableException("Le service des capteurs est indisponible.", exception);
        } catch (RuntimeException exception) {
            throw new IrrigationUnavailableException("Une mesure locale d'humidité est inexploitable.", exception);
        }
    }
}
