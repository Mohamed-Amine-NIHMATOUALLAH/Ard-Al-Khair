package ma.ardalkhair.dashboard.services;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DashboardServiceTest {
    @Test
    void agrègeLesDonnéesMétierAvecLeJetonDeLUtilisateur() {
        var client = WebClient.builder().exchangeFunction(request -> {
            assertThat(request.headers().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer utilisateur");
            var body = switch (request.url().getPath()) {
                case "/api/v1/parcels" -> """
                        [{"superficieHectares":1.2,"version":0},{"superficieHectares":2.5,"version":0}]
                        """;
                case "/api/v1/sensors" -> """
                        [{"actif":true,"version":0},{"actif":true,"version":0},{"actif":false,"version":0}]
                        """;
                default -> throw new AssertionError(request.url());
            };
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(body).build());
        }).build();

        var result = service(client).getStats("utilisateur");
        assertThat(result.totalParcelles()).isEqualTo(2);
        assertThat(result.surfaceTotale()).isEqualByComparingTo("3.7");
        assertThat(result.totalCapteurs()).isEqualTo(3);
        assertThat(result.capteursActifs()).isEqualTo(2);
    }

    @Test
    void remonteLaPanneAuLieuDeFournirDesChiffresInventés() {
        var client = WebClient.builder().exchangeFunction(request ->
                Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build())).build();

        assertThatThrownBy(() -> service(client).getStats("utilisateur"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    private DashboardService service(WebClient client) {
        return new DashboardService(client, "http://parcel-service:8082", "http://sensor-service:8083");
    }
}
