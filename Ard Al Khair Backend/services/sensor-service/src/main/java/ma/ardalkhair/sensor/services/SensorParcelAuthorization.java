package ma.ardalkhair.sensor.services;

import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SensorParcelAuthorization {
    private final RestClient parcels;

    public SensorParcelAuthorization(@Value("${sensor.parcel-service-url:http://parcel-service:8082}") String url) {
        this.parcels = RestClient.builder().baseUrl(url).build();
    }

    public void assertOwned(UUID parcelId, Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise.");
        }
        try {
            Map<?, ?> parcel = parcels.get().uri("/api/v1/parcels/{id}", parcelId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getTokenValue())
                    .retrieve().body(Map.class);
            if (parcel == null || !parcelId.toString().equals(parcel.get("id"))) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable.");
            }
        } catch (RestClientResponseException error) {
            if (error.getStatusCode().value() == 404 || error.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable.");
            }
            if (error.getStatusCode().value() == 401) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification invalide.");
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Parcelles indisponibles.");
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Parcelles indisponibles.");
        }
    }
}
