package ma.ardalkhair.access.infrastructure.security;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import ma.ardalkhair.access.application.port.in.FournisseurIdentiteIndisponible;
import ma.ardalkhair.access.application.port.in.VerificationEmailCourant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
class VerificationEmailKeycloak implements VerificationEmailCourant {
    private final RestClient client;
    private final URI userInfo;

    VerificationEmailKeycloak(@Value("${ACCESS_OIDC_USERINFO:${spring.security.oauth2.resourceserver.jwt.issuer-uri}/protocol/openid-connect/userinfo}")
                              URI userInfo) {
        this.userInfo = userInfo;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(3));
        this.client = RestClient.builder().requestFactory(requests).build();
    }

    @Override
    public boolean confirme(String jeton, String sujet, String email) {
        try {
            Map<?, ?> claims = client.get().uri(userInfo).accept(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBearerAuth(jeton))
                    .retrieve().onStatus(status -> status.is3xxRedirection(), (request, response) -> {
                        throw new FournisseurIdentiteIndisponible();
                    }).body(Map.class);
            return claims != null && sujet.equals(claims.get("sub")) && email.equals(claims.get("email"))
                    && Boolean.TRUE.equals(claims.get("email_verified"));
        } catch (RestClientResponseException exception) {
            int code = exception.getStatusCode().value();
            if (code == 401 || code == 403) {
                return false;
            }
            throw new FournisseurIdentiteIndisponible();
        } catch (RestClientException exception) {
            throw new FournisseurIdentiteIndisponible();
        }
    }
}
