package ma.ardalkhair.notification.exceptions;

import java.util.UUID;

public class NotificationAccessDeniedException extends RuntimeException {
    public NotificationAccessDeniedException(UUID id) {
        super("Accès refusé à la notification : " + id);
    }
}
