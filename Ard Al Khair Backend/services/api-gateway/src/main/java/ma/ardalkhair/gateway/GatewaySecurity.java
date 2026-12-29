package ma.ardalkhair.gateway;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
class GatewaySecurity {
    private static final Logger log = LoggerFactory.getLogger(GatewaySecurity.class);

    @Bean
    @Order(2)
    SecurityWebFilterChain gatewaySecurityChain(
            ServerHttpSecurity http,
            CorsConfigurationSource origins,
            @Value("${gateway.local-auth-bypass:false}") boolean localAuthBypass) {
        log.info("🔓 Gateway Security Configuration - localAuthBypass: {}", localAuthBypass);
        return http
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(origins))
                .authorizeExchange(exchange -> {
                    exchange.pathMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    if (localAuthBypass) {
                        // Mode bypass : toutes les routes sont accessibles
                        exchange.anyExchange().permitAll();
                    } else {
                        AccessRoutes.ROUTES.forEach(route -> exchange.pathMatchers(route.method(), route.paths())
                                .authenticated());
                        DomainRoutes.ROUTES.forEach(route -> exchange.pathMatchers(route.method(), route.paths())
                                .authenticated());
                        exchange.pathMatchers("/actuator/**", "/eureka/**", "/internal/**", "/v3/api-docs/**",
                                "/swagger-ui/**", "/swagger-ui.html").denyAll();
                        // Only the route predicates above can forward requests to Access Service.
                        exchange.pathMatchers("/api/v1/**").authenticated();
                        exchange.anyExchange().denyAll();
                    }
                })
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    ReactiveJwtDecoder keycloakJwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.audiences}") String audience) {
        var decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),
                new JwtAudienceValidator(audience),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, expiry -> expiry != null)));
        return decoder;
    }

    @Bean
    CorsConfigurationSource gatewayCors(@Value("${gateway.cors.allowed-origins}") String origins) {
        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(origins.split(","))
                .map(String::trim).filter(origin -> !origin.isEmpty()).map(GatewaySecurity::validateOrigin).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE,
                "X-Correlation-ID"));
        configuration.setExposedHeaders(List.of("X-Correlation-ID", HttpHeaders.RETRY_AFTER));
        configuration.setMaxAge(600L);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", configuration);
        source.registerCorsConfiguration("/api/history/**", configuration);
        return source;
    }

    private static String validateOrigin(String origin) {
        var uri = URI.create(origin);
        if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || !uri.getPath().isEmpty()
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("CORS origins must be explicit HTTP(S) origins");
        }
        return origin;
    }
}
