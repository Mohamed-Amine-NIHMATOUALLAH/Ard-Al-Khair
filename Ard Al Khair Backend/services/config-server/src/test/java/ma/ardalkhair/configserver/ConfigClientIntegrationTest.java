package ma.ardalkhair.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.config.client.ConfigClientProperties;
import org.springframework.cloud.config.client.ConfigServicePropertySourceLocator;
import org.springframework.core.env.PropertySource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Regression test for the HTTP 406 defect between the Config Server and the
 * real Spring Cloud Config Client (5.1.0): the client negotiates
 * {@code application/vnd.spring-cloud.config-server.v2+json} with no JSON
 * fallback, so the published configuration endpoint must produce that exact
 * media type. The test drives {@link ConfigServicePropertySourceLocator} with
 * the client's own {@link ConfigClientProperties}, which issues the same
 * request (headers, authentication, media type) as the production client.
 *
 * This test failed with 406 before the media type was corrected and must keep
 * passing afterwards.
 */
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "CONFIG_SERVER_USERNAME=fixture-user",
        "CONFIG_SERVER_PASSWORD=fixture-only-password",
        "spring.cloud.config.server.native.search-locations=classpath:/configuration/,classpath:/config-fixtures/"
})
class ConfigClientIntegrationTest {

    @LocalServerPort
    private int port;

    @Test
    void realConfigClientLoadsPublishedConfigurationAndNothingSensitive() {
        MockEnvironment loaded = loadThroughRealClient("fixture-user", "fixture-only-password");

        // Service-specific file wins over the shared application file.
        assertThat(loaded.getProperty("spring.lifecycle.timeout-per-shutdown-phase")).isEqualTo("25s");
        assertThat(loaded.getProperty("server.shutdown")).isEqualTo("graceful");
        // Profile file property passes the publication whitelist.
        assertThat(loaded.getProperty("logging.level.ma.ardalkhair")).isEqualTo("INFO");
        // Fixture secrets and placeholders are never published.
        assertThat(loaded.getProperty("jdbc.password")).isNull();
        for (PropertySource<?> source : loaded.getPropertySources()) {
            assertThat(source.getName()).doesNotContain("fixture-literal-marker", "fixture-environment-marker",
                    "fixture-only-password", "classpath:");
        }
    }

    @Test
    void realConfigClientRejectsInvalidCredentials() {
        assertThatThrownBy(() -> loadThroughRealClient("fixture-user", "incorrect-password"))
                .hasRootCauseInstanceOf(org.springframework.web.client.HttpClientErrorException.Unauthorized.class);
    }

    /**
     * Loads the remote configuration through the real client-side loading
     * mechanism (locator + request template factory + client media type) and
     * returns the resulting environment.
     */
    private MockEnvironment loadThroughRealClient(String username, String password) {
        var clientEnvironment = new MockEnvironment()
                .withProperty("spring.application.name", "access-service")
                .withProperty("spring.profiles.active", "dev");

        var properties = new ConfigClientProperties(clientEnvironment);
        properties.setEnabled(true);
        properties.setUri(new String[] { "http://127.0.0.1:" + port });
        properties.setUsername(username);
        properties.setPassword(password);
        properties.setFailFast(true);

        var locator = new ConfigServicePropertySourceLocator(properties);
        PropertySource<?> remote = locator.locate(clientEnvironment);

        var loaded = new MockEnvironment();
        loaded.getPropertySources().addFirst(remote);
        return loaded;
    }
}
