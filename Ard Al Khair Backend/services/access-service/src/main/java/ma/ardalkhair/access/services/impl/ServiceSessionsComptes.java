package ma.ardalkhair.access.services.impl;

import java.util.List;
import ma.ardalkhair.access.services.SessionsComptes;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.entities.IdentiteKeycloak;

public final class ServiceSessionsComptes implements SessionsComptes {
    private final IdentitesKeycloak keycloak;
    public ServiceSessionsComptes(IdentitesKeycloak keycloak) { this.keycloak = keycloak; }
    @Override public List<String> lister(IdentiteKeycloak identite) { return keycloak.sessions(identite.subject()); }
    @Override public void revoquer(IdentiteKeycloak identite, String sessionId) { keycloak.revoquerSession(identite.subject(), sessionId); }
}
