package ma.ardalkhair.notification.dtos.response;

import java.util.List;

public record PageNotificationResponse(
        List<NotificationResponse> notifications,
        int page,
        int taille,
        long total
) {}
