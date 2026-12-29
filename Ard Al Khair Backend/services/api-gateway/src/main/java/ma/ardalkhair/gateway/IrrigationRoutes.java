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
            @Value("${GATEWAY_IRRIGATION_URI:lb://irrigation-service}") String irrigationUri,
            @Value("${GATEWAY_IRRIGATION_DEMO_URI:http://irrigation-engine:8001}") String demoUri) {
        return builder.routes()
                .route("irrigation-synthetic-demo", route -> route.path("/api/v1/demo/irrigation/{operation}")
                        .filters(filters -> filters.stripPrefix(4).prefixPath("/irrigation/demo"))
                        .metadata("response-timeout", 180_000)
                        .uri(demoUri))
                .route("irrigation-v1", route -> route.path("/api/v1/irrigation/**")
                        .uri(irrigationUri))
                .build();
    }
}
