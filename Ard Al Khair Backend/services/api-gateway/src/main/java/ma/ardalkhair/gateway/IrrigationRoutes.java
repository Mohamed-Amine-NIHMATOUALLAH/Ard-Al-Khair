package ma.ardalkhair.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class IrrigationRoutes {
    @Bean
    RouteLocator irrigationRouteLocator(RouteLocatorBuilder builder,
            @Value("${GATEWAY_IRRIGATION_URI:lb://irrigation-service}") String irrigationUri) {
        return builder.routes()
                .route("irrigation-v1", route -> route.path("/api/v1/irrigation/**")
                        .uri(irrigationUri))
                .build();
    }
}