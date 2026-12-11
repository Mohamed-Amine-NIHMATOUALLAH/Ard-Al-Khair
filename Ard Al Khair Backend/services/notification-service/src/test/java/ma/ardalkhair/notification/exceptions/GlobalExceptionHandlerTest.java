package ma.ardalkhair.notification.exceptions;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/** Tests unitaires du gestionnaire global d'exceptions (Problem Details RFC 9457). */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleNotFound_retourne_404() {
        var pd = handler.handleNotFound(new NotificationNotFoundException(UUID.randomUUID()));
        assertThat(pd.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(pd.getTitle()).isEqualTo("Notification introuvable");
    }

    @Test
    void handleDenied_retourne_403() {
        var pd = handler.handleDenied(new NotificationAccessDeniedException(UUID.randomUUID()));
        assertThat(pd.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
        assertThat(pd.getTitle()).isEqualTo("Accès refusé");
    }

    @Test
    void handleBadRequest_retourne_400() {
        var pd = handler.handleBadRequest(new IllegalArgumentException("param invalide"));
        assertThat(pd.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(pd.getTitle()).isEqualTo("Requête invalide");
        assertThat(pd.getDetail()).isEqualTo("param invalide");
    }
}
