package ma.ardalkhair.gateway;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
class AccessRequestFilter implements GlobalFilter, Ordered {
    private final int capacity;
    private double tokens;
    private long lastRefill = System.nanoTime();

    AccessRequestFilter(@Value("${gateway.rate-limit.requests-per-second}") int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("gateway.rate-limit.requests-per-second must be positive");
        }
        this.capacity = capacity;
        this.tokens = capacity;
    }

    @Override
    public int getOrder() {
        return -2;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!acquire()) {
            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, "1");
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange).onErrorMap(IOException.class,
                cause -> new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Access Service connection failed", cause));
    }

    private synchronized boolean acquire() {
        var now = System.nanoTime();
        tokens = Math.min(capacity, tokens + (now - lastRefill) * (double) capacity / TimeUnit.SECONDS.toNanos(1));
        lastRefill = now;
        if (tokens < 1) {
            return false;
        }
        tokens--;
        return true;
    }
}