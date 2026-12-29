package ma.ardalkhair.disease.service;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.assertj.core.api.Assertions.assertThat;

class AdvisorAccessTest {
    @Test void requiresAgriculturalAdvisorAndVerifiedEmail() {
        assertThat(AdvisorAccess.verifiedEmail(jwt("AGRICULTEUR", true))).isNull();
        assertThat(AdvisorAccess.verifiedEmail(jwt("ADMINISTRATEUR", true))).isNull();
        assertThat(AdvisorAccess.verifiedEmail(jwt("CONSEILLER_AGRICOLE", false))).isNull();
        assertThat(AdvisorAccess.verifiedEmail(jwt("CONSEILLER_AGRICOLE", true))).isEqualTo("advisor@example.test");
    }

    private Jwt jwt(String role, boolean verified) {
        return Jwt.withTokenValue("test")
                .header("alg", "RS256").subject("advisor")
                .claim("realm_access", Map.of("roles", List.of(role)))
                .claim("email", "Advisor@Example.Test").claim("email_verified", verified).build();
    }
}
