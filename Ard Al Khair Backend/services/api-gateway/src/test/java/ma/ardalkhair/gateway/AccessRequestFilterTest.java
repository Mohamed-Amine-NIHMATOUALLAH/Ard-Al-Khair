package ma.ardalkhair.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class AccessRequestFilterTest {
    @Test
    void rejectsRequestsAboveGlobalBudgetWithRetryAfter() {
        var limiter = new AccessRequestFilter(1);
        var first = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/accounts/me"));
        var second = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/accounts/me"));
        limiter.filter(first, passed -> {
            passed.getResponse().setStatusCode(HttpStatus.OK);
            return Mono.empty();
        }).block();
        limiter.filter(second, ignored -> Mono.error(new AssertionError("The upstream route must not execute"))).block();

        assertThat(first.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(second.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
    }
}