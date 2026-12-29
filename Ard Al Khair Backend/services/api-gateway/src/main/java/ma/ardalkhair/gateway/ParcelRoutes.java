package ma.ardalkhair.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class ParcelRoutes {
    private static final String PARCELS = "/api/v1/parcels";

    static final List<Route> ROUTES = List.of(
            new Route("parcel-v1-queries", HttpMethod.GET, new String[]{
                    PARCELS, PARCELS + "/{id}", PARCELS + "/{id}/soil-analysis"
            }),
            new Route("parcel-v1-mutations", HttpMethod.POST, new String[]{
                    PARCELS, PARCELS + "/{id}/soil-analysis"
            }),
            new Route("parcel-v1-updates", HttpMethod.PUT, new String[]{
                    PARCELS + "/{id}"
            }),
            new Route("parcel-v1-deletions", HttpMethod.DELETE, new String[]{
                    PARCELS + "/{id}"
            })
    );

    @Bean
    RouteLocator parcelRouteLocator(RouteLocatorBuilder builder,
            @Value("${GATEWAY_PARCEL_URI:lb://parcel-service}") String parcelUri) {
        var routes = builder.routes();
        ROUTES.forEach(route -> routes.route(route.id(),
                predicate -> predicate.path(false, route.paths()).and().method(route.method()).uri(parcelUri)));
        return routes.build();
    }

    record Route(String id, HttpMethod method, String[] paths) { }
}
