package ma.ardalkhair.access.services;

import java.util.List;
import ma.ardalkhair.access.entities.IdentiteKeycloak;

public interface SessionsComptes {
    List<String> lister(IdentiteKeycloak identite);
    void revoquer(IdentiteKeycloak identite, String sessionId);
}
