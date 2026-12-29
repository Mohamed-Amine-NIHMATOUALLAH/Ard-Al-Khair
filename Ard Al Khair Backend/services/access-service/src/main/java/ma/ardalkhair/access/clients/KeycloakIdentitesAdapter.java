package ma.ardalkhair.access.clients;

import java.util.List;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import ma.ardalkhair.access.exceptions.ErreurKeycloakTechnique;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import org.keycloak.OAuth2Constants;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.KeycloakBuilder;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "ACCESS_KEYCLOAK_CLIENT_SECRET")
class KeycloakClientConfiguration {
    @Bean(destroyMethod = "close")
    Keycloak keycloakClient(@Value("${ACCESS_KEYCLOAK_URL:http://keycloak:8080}") String url,
            @Value("${ACCESS_KEYCLOAK_REALM:ard-al-khair}") String realm,
            @Value("${ACCESS_KEYCLOAK_CLIENT_ID:ard-access-service}") String client,
            @Value("${ACCESS_KEYCLOAK_CLIENT_SECRET:}") String secret) {
        if (secret.isBlank()) throw new IllegalStateException("Le secret Keycloak doit être injecté par l'environnement.");
        return KeycloakBuilder.builder().serverUrl(url).realm(realm).clientId(client).clientSecret(secret)
                .grantType(OAuth2Constants.CLIENT_CREDENTIALS).build();
    }
}

@Component
@ConditionalOnProperty(name = "ACCESS_KEYCLOAK_CLIENT_SECRET")
public class KeycloakIdentitesAdapter implements IdentitesKeycloak {
    private final Keycloak client;
    private final String realm;
    private final String issuer;

    public KeycloakIdentitesAdapter(Keycloak client,
            @Value("${ACCESS_KEYCLOAK_REALM:ard-al-khair}") String realm,
            @Value("${ACCESS_OIDC_ISSUER:http://localhost:9090/realms/ard-al-khair}") String issuer) {
        this.client = client; this.realm = realm; this.issuer = issuer;
    }

    @Override public IdentiteKeycloak inviter(String email, String nom, String prenom, Role role) {
        var representation = new UserRepresentation();
        representation.setEmail(email); representation.setUsername(email);
        representation.setFirstName(prenom); representation.setLastName(nom);
        representation.setEnabled(true); representation.setEmailVerified(false);
        try (var response = client.realm(realm).users().create(representation)) {
            if (response.getStatus() / 100 != 2) throw new IllegalStateException("Création d'identité Keycloak refusée.");
            var location = response.getLocation().toString();
            var subject = location.substring(location.lastIndexOf('/') + 1);
            var user = user(subject);
            user.roles().realmLevel().add(List.of(roleRepresentation(role)));
            try {
                user.executeActionsEmail(List.of("VERIFY_EMAIL", "UPDATE_PASSWORD"));
            } catch (Exception ignored) {
                // SMTP local optionnel : le compte est déjà créé dans Keycloak.
            }
            return new IdentiteKeycloak(issuer, subject);
        }
    }

    @Override public void activer(String subject) { updateEnabled(subject, true); }
    @Override public void bloquer(String subject) { updateEnabled(subject, false); }
    @Override public void desactiver(String subject) { updateEnabled(subject, false); }
    @Override public void revoquerSessions(String subject) { user(subject).logout(); }
    @Override public void attribuerRole(String subject, Role role) { user(subject).roles().realmLevel().add(List.of(roleRepresentation(role))); }
    @Override public void retirerRole(String subject, Role role) { user(subject).roles().realmLevel().remove(List.of(roleRepresentation(role))); }
    @Override public boolean estOperationnelle(String subject, Role role) {
        var representation = user(subject).toRepresentation();
        return Boolean.TRUE.equals(representation.isEnabled())
                && user(subject).roles().realmLevel().listEffective().stream().anyMatch(r -> role.name().equals(r.getName()));
    }
    @Override public List<String> sessions(String subject) {
        try {
            return user(subject).getUserSessions().stream().map(s -> s.getId()).toList();
        } catch (WebApplicationException exception) {
            var status = exception.getResponse() == null ? 0 : exception.getResponse().getStatus();
            var code = switch (status) {
                case 401 -> "KEYCLOAK_ADMIN_UNAUTHORIZED";
                case 403 -> "KEYCLOAK_ADMIN_FORBIDDEN";
                case 404 -> "KEYCLOAK_IDENTITY_NOT_FOUND";
                default -> "KEYCLOAK_ADMIN_HTTP_ERROR";
            };
            throw technique(code, exception);
        } catch (ProcessingException exception) {
            throw technique("KEYCLOAK_UNAVAILABLE", exception);
        }
    }
    @Override public void revoquerSession(String subject, String sessionId) {
        if (!sessions(subject).contains(sessionId)) throw new SecurityException("Session étrangère ou inconnue.");
        client.realm(realm).deleteSession(sessionId, false);
    }

    private UserResource user(String subject) { return client.realm(realm).users().get(subject); }
    private ErreurKeycloakTechnique technique(String code, RuntimeException exception) {
        return new ErreurKeycloakTechnique(code, "Échec de l'appel technique Keycloak.", exception);
    }
    private void updateEnabled(String subject, boolean enabled) { var u = user(subject); var r = u.toRepresentation(); r.setEnabled(enabled); u.update(r); }
    private RoleRepresentation roleRepresentation(Role role) {
        var r = client.realm(realm).roles().get(role.name()).toRepresentation();
        return r == null ? new RoleRepresentation(role.name(), role.name(), false) : r;
    }
}
