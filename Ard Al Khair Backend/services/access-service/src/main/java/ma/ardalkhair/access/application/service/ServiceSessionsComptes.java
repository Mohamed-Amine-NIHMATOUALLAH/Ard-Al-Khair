package ma.ardalkhair.access.application.service;

import java.util.List;
import ma.ardalkhair.access.application.port.in.SessionsComptes;
import ma.ardalkhair.access.application.port.out.IdentitesKeycloak;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public final class ServiceSessionsComptes implements SessionsComptes {
    private final IdentitesKeycloak keycloak;
    public ServiceSessionsComptes(IdentitesKeycloak keycloak) { this.keycloak = keycloak; }
    @Override public List<String> lister(IdentiteKeycloak identite) { return keycloak.sessions(identite.subject()); }
    @Override public void revoquer(IdentiteKeycloak identite, String sessionId) { keycloak.revoquerSession(identite.subject(), sessionId); }
}
