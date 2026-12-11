package ma.ardalkhair.gateway;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class IrrigationRoutes {
    @Bean
    RouteLocator irrigationRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("irrigation-v1", route -> route.path("/api/v1/irrigation/**")
                        .uri("lb://irrigation-service"))
                .build();
    }
}