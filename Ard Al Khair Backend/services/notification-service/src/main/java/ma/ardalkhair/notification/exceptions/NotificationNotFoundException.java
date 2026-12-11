package ma.ardalkhair.notification.exceptions;

import java.util.UUID;

public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException(UUID id) {
        super("Notification introuvable : " + id);
    }
}
