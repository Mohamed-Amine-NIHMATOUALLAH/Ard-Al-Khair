package ma.ardalkhair.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class SensorRoutes {
    private static final String SENSORS = "/api/v1/sensors";
    private static final String MEASUREMENTS = "/measurements";

    static final List<Route> ROUTES = List.of(
            new Route("sensor-v1-queries", HttpMethod.GET, new String[]{
                    SENSORS, SENSORS + "/{id}", SENSORS + "/{id}" + MEASUREMENTS
            }),
            new Route("sensor-v1-mutations", HttpMethod.POST, new String[]{
                    SENSORS, SENSORS + "/{id}" + MEASUREMENTS
            }),
            new Route("sensor-v1-updates", HttpMethod.PUT, new String[]{
                    SENSORS + "/{id}"
            }),
            new Route("sensor-v1-association", HttpMethod.PATCH, new String[]{
                    SENSORS + "/{id}/association"
            }),
            new Route("sensor-v1-deletions", HttpMethod.DELETE, new String[]{
                    SENSORS + "/{id}"
            })
    );

    @Bean
    RouteLocator sensorRouteLocator(RouteLocatorBuilder builder,
            @Value("${GATEWAY_SENSOR_URI:lb://sensor-service}") String sensorUri) {
        var routes = builder.routes();
        ROUTES.forEach(route -> routes.route(route.id(),
                predicate -> predicate.path(false, route.paths()).and().method(route.method()).uri(sensorUri)));
        return routes.build();
    }

    record Route(String id, HttpMethod method, String[] paths) { }
}
