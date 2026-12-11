package ma.ardalkhair.irrigation.clients;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

public interface ParcelAuthorizationClient {
    void assertOwned(UUID parcelId, Jwt userToken);
}
