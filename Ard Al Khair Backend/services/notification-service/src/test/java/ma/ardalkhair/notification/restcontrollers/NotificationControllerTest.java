package ma.ardalkhair.notification.restcontrollers;

import ma.ardalkhair.notification.dtos.response.NotificationResponse;
import ma.ardalkhair.notification.dtos.response.PageNotificationResponse;
import ma.ardalkhair.notification.enums.*;
import ma.ardalkhair.notification.exceptions.NotificationAccessDeniedException;
import ma.ardalkhair.notification.exceptions.NotificationNotFoundException;
import ma.ardalkhair.notification.services.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Tests du contrôleur en instanciation directe — pattern access-service. */
class NotificationControllerTest {

    private static final UUID DEST = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    private final NotificationService service = mock(NotificationService.class);
    private final NotificationController controller = new NotificationController(service);

    private Jwt jwt(UUID sub) {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(sub.toString())
                .claim("aud", List.of("ard-notification-service"))
                .build();
    }

    private NotificationResponse aResponse(UUID id) {
        return new NotificationResponse(id, TypeNotification.DIAGNOSTIC,
                Priorite.INFO, StatutNotification.NON_LUE, CanalNotification.APPLICATION,
                "k.t", "k.m", null, null, T0, null);
    }

    @Test
    void lister_retourne_200_et_delegue_au_service() {
        when(service.lister(eq(DEST), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PageNotificationResponse(List.of(), 0, 20, 0));
        var resp = controller.lister(jwt(DEST), null, null, null, 0, 20);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().total()).isEqualTo(0);
    }

    @Test
    void aucune_boite_partagee_sans_identite() {
        assertThatThrownBy(() -> controller.unreadCount(null))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode().value()).isEqualTo(401);
        verifyNoInteractions(service);
    }

    @Test
    void unreadCount_retourne_compteur() {
        when(service.compterNonLues(DEST)).thenReturn(3L);
        var resp = controller.unreadCount(jwt(DEST));
        assertThat(resp.getBody()).containsEntry("count", 3L);
    }

    @Test
    void getById_retourne_notification() {
        var id = UUID.randomUUID();
        when(service.consulterParId(DEST, id)).thenReturn(aResponse(id));
        var resp = controller.getById(jwt(DEST), id);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void getById_propage_introuvable() {
        var id = UUID.randomUUID();
        when(service.consulterParId(DEST, id)).thenThrow(new NotificationNotFoundException(id));
        assertThatThrownBy(() -> controller.getById(jwt(DEST), id))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    void getById_propage_acces_refuse() {
        var id = UUID.randomUUID();
        when(service.consulterParId(DEST, id)).thenThrow(new NotificationAccessDeniedException(id));
        assertThatThrownBy(() -> controller.getById(jwt(DEST), id))
                .isInstanceOf(NotificationAccessDeniedException.class);
    }

    @Test
    void markRead_retourne_notification_mise_a_jour() {
        var id = UUID.randomUUID();
        when(service.marquerLue(DEST, id)).thenReturn(aResponse(id));
        var resp = controller.markRead(jwt(DEST), id);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void markAllRead_retourne_updated() {
        when(service.marquerToutesLues(DEST)).thenReturn(5);
        var resp = controller.markAllRead(jwt(DEST));
        assertThat(resp.getBody()).containsEntry("updated", 5);
    }

    @Test
    void sujet_extrait_depuis_jwt_et_jamais_depuis_param() {
        // Vérifie que le destinataireId vient du JWT (DEST), pas d'un paramètre
        UUID autreUser = UUID.randomUUID();
        when(service.lister(eq(DEST), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageNotificationResponse(List.of(), 0, 20, 0));
        // On appelle avec le JWT de DEST : le service reçoit DEST, pas autreUser
        controller.lister(jwt(DEST), null, null, null, 0, 20);
        verify(service).lister(eq(DEST), any(), any(), any(), anyInt(), anyInt());
        verify(service, never()).lister(eq(autreUser), any(), any(), any(), anyInt(), anyInt());
    }
}
