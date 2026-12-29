package ma.ardalkhair.dashboard.services;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import ma.ardalkhair.dashboard.dtos.response.DashboardStatsResponse;
import ma.ardalkhair.dashboard.dtos.response.ParcelResponse;
import ma.ardalkhair.dashboard.dtos.response.SensorResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

@Service
public class DashboardService {
    private final WebClient webClient;
    private final String parcelServiceUrl;
    private final String sensorServiceUrl;

    public DashboardService(WebClient webClient,
            @Value("${dashboard.parcel-service-url}") String parcelServiceUrl,
            @Value("${dashboard.sensor-service-url}") String sensorServiceUrl) {
        this.webClient = webClient;
        this.parcelServiceUrl = parcelServiceUrl;
        this.sensorServiceUrl = sensorServiceUrl;
    }

    public DashboardStatsResponse getStats(String token) {
        var parcels = fetch(parcelServiceUrl + "/api/v1/parcels", token,
                new ParameterizedTypeReference<List<ParcelResponse>>() {});
        var sensors = fetch(sensorServiceUrl + "/api/v1/sensors", token,
                new ParameterizedTypeReference<List<SensorResponse>>() {});
        return Mono.zip(parcels, sensors, (ownedParcels, ownedSensors) ->
                new DashboardStatsResponse(
                        ownedParcels.size(),
                        ownedParcels.stream().map(ParcelResponse::superficieHectares)
                                .reduce(BigDecimal.ZERO, BigDecimal::add),
                        ownedSensors.size(),
                        ownedSensors.stream().filter(SensorResponse::actif).count()))
                .timeout(Duration.ofSeconds(8))
                .onErrorMap(error -> new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Les statistiques des parcelles ou capteurs sont indisponibles.", error))
                .block();
    }

    private <T> Mono<T> fetch(String url, String token, ParameterizedTypeReference<T> type) {
        return webClient.get().uri(url).headers(headers -> headers.setBearerAuth(token))
                .retrieve().bodyToMono(type)
                .switchIfEmpty(Mono.error(new IllegalStateException("Réponse métier vide")));
    }
}
