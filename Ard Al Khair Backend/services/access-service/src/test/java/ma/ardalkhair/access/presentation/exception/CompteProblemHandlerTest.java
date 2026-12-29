package ma.ardalkhair.access.presentation.exception;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import ma.ardalkhair.access.exceptions.ErreurKeycloakTechnique;
import ma.ardalkhair.access.exceptions.CompteProblemHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CompteProblemHandlerTest {
    private final CompteProblemHandler handler = new CompteProblemHandler();

    @Test void mapsForbiddenAndConflictErrors() {
        assertEquals(HttpStatus.FORBIDDEN.value(), handler.accesRefuse().getStatus());
        assertEquals(HttpStatus.CONFLICT.value(), handler.versionIncompatible().getStatus());
        assertEquals(HttpStatus.CONFLICT.value(), handler.confirmationEmailEnConflit().getStatus());
    }

    @Test void mapsProviderNotFoundAndReauthentication() {
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), handler.fournisseurIndisponible().getStatus());
        var p = handler.reauthentification();
        assertEquals(HttpStatus.FORBIDDEN.value(), p.getStatus());
        assertEquals("REAUTHENTICATION_REQUIRED", p.getProperties().get("code"));
        assertEquals(HttpStatus.NOT_FOUND.value(), handler.compteIntrouvable().getStatus());
    }

    @Test void mapsTechnicalKeycloakErrorWithoutLeakingCause() {
        var p = handler.erreurKeycloak(new ErreurKeycloakTechnique("KEYCLOAK_ADMIN_FORBIDDEN", "internal", new RuntimeException("secret")));
        assertEquals(HttpStatus.BAD_GATEWAY.value(), p.getStatus());
        assertEquals("KEYCLOAK_ADMIN_FORBIDDEN", p.getProperties().get("code"));
        assertFalse(p.toString().contains("internal"));
    }
}
