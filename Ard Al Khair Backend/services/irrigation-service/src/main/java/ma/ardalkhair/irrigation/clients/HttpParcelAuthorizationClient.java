package ma.ardalkhair.irrigation.clients;

import java.util.UUID;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.exceptions.IrrigationUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

@Component
public class HttpParcelAuthorizationClient implements ParcelAuthorizationClient {
    private final RestClient restClient;

    public HttpParcelAuthorizationClient(
            @Value("${ard.irrigation.parcel-service-url:http://parcel-service:8082}") String baseUrl) {
        restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    @Override
    public void assertOwned(UUID parcelId, Jwt userToken) {
        try {
            JsonNode parcel = restClient.get()
                    .uri("/api/v1/parcels/{id}", parcelId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken.getTokenValue())
                    .retrieve()
                    .body(JsonNode.class);
            if (parcel == null || !parcelId.toString().equals(parcel.path("id").asString())) {
                throw new IrrigationNotFoundException("Parcelle introuvable.");
            }
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new IrrigationNotFoundException("Parcelle introuvable.");
            }
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new AccessDeniedException("L'utilisateur ne possède pas cette parcelle.");
            }
            throw new IrrigationUnavailableException("Le service des parcelles est indisponible.", exception);
        }
    }
}
