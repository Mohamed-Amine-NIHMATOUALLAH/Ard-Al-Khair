package ma.ardalkhair.access.application.port.in;

import java.util.List;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public interface SessionsComptes {
    List<String> lister(IdentiteKeycloak identite);
    void revoquer(IdentiteKeycloak identite, String sessionId);
}
