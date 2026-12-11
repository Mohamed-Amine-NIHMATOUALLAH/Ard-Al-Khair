package ma.ardalkhair.access.restcontrollers;

import java.util.List;
import ma.ardalkhair.access.services.SessionsComptes;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@ConditionalOnBean(SessionsComptes.class)
public class SessionsController {
    private final SessionsComptes sessions;

    public SessionsController(SessionsComptes sessions) {
        this.sessions = sessions;
    }

    @GetMapping("/api/v1/accounts/me/sessions")
    List<String> propres(@AuthenticationPrincipal Jwt jwt) {
        return sessions.lister(ComptesPersonnelsController.identite(jwt));
    }

    @DeleteMapping("/api/v1/accounts/me/sessions/{sessionId}")
    void revoquer(@AuthenticationPrincipal Jwt jwt, @PathVariable String sessionId) {
        sessions.revoquer(ComptesPersonnelsController.identite(jwt), sessionId);
    }
}
