package ma.ardalkhair.access.infrastructure.security;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;
import ma.ardalkhair.access.exceptions.FournisseurIdentiteIndisponible;
import ma.ardalkhair.access.clients.VerificationEmailKeycloak;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VerificationEmailKeycloakTest {
    private HttpServer serveur;
    private VerificationEmailKeycloak verification;

    @BeforeEach
    void demarrer() throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.start();
        verification = new VerificationEmailKeycloak(
                URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + "/userinfo"));
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    @Test
    void refuseUneAdresseDevenueObsoleteDansLeJeton() {
        repondre(200, """
                {"sub":"sujet","email":"nouveau@example.test","email_verified":true}
                """);
        assertThat(verification.confirme("fixture", "sujet", "ancien@example.test")).isFalse();
        assertThat(verification.confirme("fixture", "autre", "nouveau@example.test")).isFalse();
        assertThat(verification.confirme("fixture", "sujet", "nouveau@example.test")).isTrue();
    }

    @Test
    void neConvertitPasUneChaineEnPreuveBooleenne() {
        repondre(200, """
                {"sub":"sujet","email":"test@example.test","email_verified":"true"}
                """);
        assertThat(verification.confirme("fixture", "sujet", "test@example.test")).isFalse();
    }

    @Test
    void refuseLaPreuveSiKeycloakRefuseLeJeton() {
        repondre(401, "");
        assertThat(verification.confirme("fixture", "sujet", "test@example.test")).isFalse();
    }

    @Test
    void transformeUnePanneEnErreurSansContenuDistant() {
        repondre(503, "fixture");
        assertThatThrownBy(() -> verification.confirme("fixture", "sujet", "test@example.test"))
                .isInstanceOf(FournisseurIdentiteIndisponible.class).hasNoCause();
    }

    private void repondre(int statut, String corps) {
        serveur.createContext("/userinfo", échange -> {
            try (échange) {
                int code = "Bearer fixture".equals(échange.getRequestHeaders().getFirst("Authorization"))
                        ? statut : 400;
                byte[] bytes = corps.getBytes(StandardCharsets.UTF_8);
                échange.getResponseHeaders().set("Content-Type", "application/json");
                échange.sendResponseHeaders(code, bytes.length);
                échange.getResponseBody().write(bytes);
            }
        });
    }
}
