package ma.ardalkhair.notification.restcontrollers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ma.ardalkhair.notification.dtos.response.NotificationResponse;
import ma.ardalkhair.notification.dtos.response.PageNotificationResponse;
import ma.ardalkhair.notification.enums.Priorite;
import ma.ardalkhair.notification.enums.StatutNotification;
import ma.ardalkhair.notification.enums.TypeNotification;
import ma.ardalkhair.notification.services.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "Gestion des notifications utilisateur")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les notifications paginées du compte authentifié")
    public ResponseEntity<PageNotificationResponse> lister(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TypeNotification type,
            @RequestParam(required = false) Priorite priorite,
            @RequestParam(required = false) StatutNotification statut,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        return ResponseEntity.ok(service.lister(sujet(jwt), type, priorite, statut, page, taille));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Nombre de notifications non lues")
    public ResponseEntity<Map<String, Long>> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(Map.of("count", service.compterNonLues(sujet(jwt))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Détail d'une notification")
    public ResponseEntity<NotificationResponse> getById(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ResponseEntity.ok(service.consulterParId(sujet(jwt), id));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Marquer une notification comme lue (idempotent)")
    public ResponseEntity<NotificationResponse> markRead(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ResponseEntity.ok(service.marquerLue(sujet(jwt), id));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Marquer toutes les notifications NON_LUE comme LUE")
    public ResponseEntity<Map<String, Integer>> markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(Map.of("updated", service.marquerToutesLues(sujet(jwt))));
    }

    /** Extrait le subject Keycloak (UUID) du JWT. Jamais fourni par le frontend. */
    private UUID sujet(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException invalidSubject) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }
}
