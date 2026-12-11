package ma.ardalkhair.access.clients;

import java.util.List;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;

/** Boundary for identity provisioning. Implementations must never expose credentials. */
public interface IdentitesKeycloak {
    IdentiteKeycloak inviter(String email, String nom, String prenom, Role role);
    void activer(String subject);
    void bloquer(String subject);
    void desactiver(String subject);
    void revoquerSessions(String subject);
    void attribuerRole(String subject, Role role);
    void retirerRole(String subject, Role role);
    boolean estOperationnelle(String subject, Role role);
    List<String> sessions(String subject);
    void revoquerSession(String subject, String sessionId);
}
