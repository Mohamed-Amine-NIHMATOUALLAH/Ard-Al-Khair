package ma.ardalkhair.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class AccessRoutes {
    private static final String ACCOUNTS = "/api/v1/accounts";
    private static final String ME = ACCOUNTS + "/me";

    static final List<Route> ROUTES = List.of(
            new Route("access-v1-queries", HttpMethod.GET, new String[]{
                    ACCOUNTS, ACCOUNTS + "/{id}", ME, ME + "/status", ME + "/sessions",
                    "/api/v1/roles", "/api/v1/permissions"
            }),
            new Route("access-v1-registration", HttpMethod.POST, new String[]{
                    ACCOUNTS + "/registration", ACCOUNTS + "/register"
            }),
            new Route("access-v1-mutations", HttpMethod.POST, new String[]{
                    ACCOUNTS + "/advisors", ACCOUNTS + "/administrators",
                    ACCOUNTS + "/{id}/{operation:activate|reactivate|unblock|block|disable}", ACCOUNTS + "/{id}/roles/{role}",
                    ME + "/email-change", ME + "/email-change/confirm"
            }),
            new Route("access-v1-profile", HttpMethod.PATCH, new String[]{ME}),
            new Route("access-v1-deletions", HttpMethod.DELETE, new String[]{
                    ACCOUNTS + "/{id}/roles", ACCOUNTS + "/{id}/sessions", ME + "/sessions/{sessionId}"
            })
    );

    @Bean
    RouteLocator accessRouteLocator(RouteLocatorBuilder builder,
            @Value("${GATEWAY_ACCESS_URI:lb://access-service}") String accessUri) {
        var routes = builder.routes();
        ROUTES.forEach(route -> routes.route(route.id(),
                predicate -> predicate.path(false, route.paths()).and().method(route.method()).uri(accessUri)));
        return routes.build();
    }

    record Route(String id, HttpMethod method, String[] paths) { }
}
