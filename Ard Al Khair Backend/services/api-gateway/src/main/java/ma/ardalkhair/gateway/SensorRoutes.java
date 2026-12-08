package ma.ardalkhair.gateway;

import java.util.List;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class SensorRoutes {
    private static final String SENSOR_SERVICE = "lb://sensor-service";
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
            new Route("sensor-v1-deletions", HttpMethod.DELETE, new String[]{
                    SENSORS + "/{id}"
            })
    );

    @Bean
    RouteLocator sensorRouteLocator(RouteLocatorBuilder builder) {
        var routes = builder.routes();
        ROUTES.forEach(route -> routes.route(route.id(),
                predicate -> predicate.path(false, route.paths()).and().method(route.method()).uri(SENSOR_SERVICE)));
        return routes.build();
    }

    record Route(String id, HttpMethod method, String[] paths) { }
}
