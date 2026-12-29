package ma.ardalkhair.disease.service;

import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import org.springframework.security.oauth2.jwt.Jwt;

public final class AdvisorAccess {
    private AdvisorAccess() {}

    public static String verifiedEmail(Jwt jwt) {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        if (realm == null || !(realm.get("roles") instanceof Collection<?> roles)
                || !roles.contains("CONSEILLER_AGRICOLE")) {
            return null;
        }
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) email = jwt.getClaimAsString("preferred_username");
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
