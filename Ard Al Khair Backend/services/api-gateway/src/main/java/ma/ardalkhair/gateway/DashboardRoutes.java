package ma.ardalkhair.gateway;

import java.util.List;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class DashboardRoutes {
    private static final String DASHBOARD = "/api/v1/dashboard";

    static final List<Route> ROUTES = List.of(
            new Route("dashboard-v1-queries", HttpMethod.GET, new String[]{
                    DASHBOARD + "/stats"
            })
    );

    @Bean
    RouteLocator dashboardRouteLocator(RouteLocatorBuilder builder,
            @Value("${GATEWAY_DASHBOARD_URI:lb://dashboard-service}") String dashboardUri) {
        var routes = builder.routes();
        ROUTES.forEach(route -> routes.route(route.id(),
                predicate -> predicate.path(false, route.paths()).and().method(route.method()).uri(dashboardUri)));
        return routes.build();
    }

    record Route(String id, HttpMethod method, String[] paths) { }
}
