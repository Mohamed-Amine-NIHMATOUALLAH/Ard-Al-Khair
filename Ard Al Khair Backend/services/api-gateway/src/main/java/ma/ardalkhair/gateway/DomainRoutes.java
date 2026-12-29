package ma.ardalkhair.gateway;

import java.util.List;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods=false)
class DomainRoutes {
  static final List<AccessRoutes.Route> ROUTES = List.of(
    new AccessRoutes.Route("disease-predictions", HttpMethod.POST, new String[]{"/api/v1/disease/predictions"}),
    new AccessRoutes.Route("disease-prediction-list", HttpMethod.GET, new String[]{"/api/v1/disease/predictions"}),
    new AccessRoutes.Route("history", HttpMethod.GET, new String[]{"/api/v1/history","/api/v1/history/**","/api/history","/api/history/**"}),
    new AccessRoutes.Route("history-report-create", HttpMethod.POST, new String[]{"/api/v1/history/reports/{type}","/api/v1/history/reports/irrigation","/api/v1/history/reports/disease"}),
    new AccessRoutes.Route("notifications", HttpMethod.GET, new String[]{"/api/v1/notifications","/api/v1/notifications/unread-count","/api/v1/notifications/{id}"}),
    new AccessRoutes.Route("notifications-mutation", HttpMethod.PATCH, new String[]{"/api/v1/notifications/{id}/read","/api/v1/notifications/read-all"})
  );
  @Bean RouteLocator domainRouteLocator(RouteLocatorBuilder builder,
      @Value("${GATEWAY_NOTIFICATION_URI:${gateway.notification-uri:lb://notification-service}}") String notificationUri,
      @Value("${GATEWAY_DISEASE_URI:lb://disease-service}") String diseaseUri,
      @Value("${GATEWAY_HISTORY_URI:lb://history-service}") String historyUri,
      @Value("${GATEWAY_PARCEL_URI:lb://parcel-service}") String parcelUri,
      @Value("${GATEWAY_SENSOR_URI:lb://sensor-service}") String sensorUri) {
    return builder.routes()
        .route("disease-service", route -> route.path("/api/v1/disease/**").uri(diseaseUri))
        .route("history-service", route -> route.path("/api/v1/history", "/api/v1/history/**", "/api/history", "/api/history/**").uri(historyUri))
        .route("notification-service", route -> route.path("/api/v1/notifications", "/api/v1/notifications/**").uri(notificationUri))
        .route("parcel-service", route -> route.path("/api/v1/parcels", "/api/v1/parcels/**").uri(parcelUri))
        .route("sensor-service", route -> route.path("/api/v1/sensors/**").uri(sensorUri))
        .build();
  }
}
