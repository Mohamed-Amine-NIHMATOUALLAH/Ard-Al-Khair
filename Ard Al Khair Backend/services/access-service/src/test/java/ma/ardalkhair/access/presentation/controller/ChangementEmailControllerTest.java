package ma.ardalkhair.access.presentation.controller;

import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.exceptions.ReauthentificationRequise;
import ma.ardalkhair.access.restcontrollers.ChangementEmailController;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChangementEmailControllerTest {
    private final UUID correlation = UUID.randomUUID();
    private final ChangementEmailController controller = new ChangementEmailController(
            (identite, authTime, email) -> {
                assertThat(identite.subject()).isEqualTo("fixture");
                assertThat(email).isEqualTo("verified@example.test");
                return correlation;
            },
            (identite, demande, version, email, emission, dateAuth) -> {
                assertThat(demande).isEqualTo(correlation);
                assertThat(version).isEqualTo(8);
                assertThat(email).isEqualTo("verified@example.test");
                return 9L;
            },
            (token, subject, email) -> subject.equals("fixture") && email.equals("verified@example.test"));

    @Test
    void prepareAvecUneAdresseActuellementVerifiee() {
        assertThat(controller.preparer(jwt(20, "verified@example.test", true)))
                .isEqualTo(new ChangementEmailController.ActionKeycloak("UPDATE_EMAIL", correlation));
    }

    @Test
    void confirmeUniquementAvecLaPreuveCourante() {
        var demande = new ChangementEmailController.DemandeConfirmation(correlation, 8L);
        assertThat(controller.confirmer(jwt(20, "verified@example.test", true), demande).version()).isEqualTo(9);
        assertThatThrownBy(() -> controller.confirmer(jwt(20, "old@example.test", true), demande))
                .isInstanceOf(ConfirmationEmailEnConflit.class);
        assertThatThrownBy(() -> controller.confirmer(jwt(20, "verified@example.test", "true"), demande))
                .isInstanceOf(ConfirmationEmailEnConflit.class);
    }

    @Test
    void exigeUneAuthentificationRecente() {
        assertThatThrownBy(() -> controller.preparer(jwt(301, "verified@example.test", true)))
                .isInstanceOf(ReauthentificationRequise.class);
    }

    private Jwt jwt(int authAge, String email, Object emailVerified) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("fixture").header("alg", "RS256")
                .issuer("https://issuer.example.test").subject("fixture")
                .issuedAt(now.minusSeconds(5)).expiresAt(now.plusSeconds(120))
                .claim("azp", "ard-frontend").claim("auth_time", now.minusSeconds(authAge))
                .claim("email", email).claim("email_verified", emailVerified).build();
    }
}
