package ma.ardalkhair.configserver;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.cloud.config.environment.Environment;
import org.springframework.cloud.config.environment.PropertySource;
import org.springframework.cloud.config.server.environment.EnvironmentRepository;
import org.springframework.cloud.config.server.environment.NoSuchLabelException;
import org.springframework.cloud.config.server.environment.NoSuchRepositoryException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class PublishedConfiguration {

    private static final Set<String> APPLICATIONS = Set.of("application", "access-service", "discovery-server",
            "api-gateway", "parcel-service", "sensor-service");
    private static final Set<String> PROFILES = Set.of("default", "local", "docker", "cloud", "dev", "test", "prod");
    private static final Map<String, Pattern> PUBLIC_PROPERTIES = Map.of(
            "server.shutdown", Pattern.compile("graceful|immediate"),
            "spring.lifecycle.timeout-per-shutdown-phase", Pattern.compile("[1-9][0-9]?s"),
            "logging.level.ma.ardalkhair", Pattern.compile("INFO|WARN|ERROR")
    );

    private final EnvironmentRepository repository;

    PublishedConfiguration(EnvironmentRepository repository) {
        this.repository = repository;
    }

    @GetMapping(path = {"/{application}/{profiles}", "/{application}/{profiles}/{label}"},
            produces = {"application/json", "application/vnd.spring-cloud.config-server.v2+json"})
    Environment configuration(@PathVariable String application, @PathVariable String profiles,
            @PathVariable(required = false) String label) {
        String[] requestedProfiles = profiles.split(",", -1);
        if (!APPLICATIONS.contains(application)
                || !Arrays.stream(requestedProfiles).allMatch(PROFILES::contains)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        Environment body;
        try {
            body = repository.findOne(application, profiles, label);
        }
        catch (NoSuchLabelException | NoSuchRepositoryException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        }
        return publish(body, requestedProfiles);
    }

    private Environment publish(Environment body, String[] requestedProfiles) {
        var published = new Environment(body.getName(), requestedProfiles, body.getLabel(), body.getVersion(),
                body.getState());
        for (PropertySource source : body.getPropertySources()) {
            var properties = new LinkedHashMap<String, String>();
            PUBLIC_PROPERTIES.forEach((key, allowedValues) -> {
                Object value = source.getSource().get(key);
                if (value instanceof String text && allowedValues.matcher(text).matches()) {
                    properties.put(key, text);
                }
            });
            if (!properties.isEmpty()) {
                // Repository URLs and local filesystem paths are internal metadata.
                published.add(new PropertySource("config-" + published.getPropertySources().size(), properties));
            }
        }
        if (published.getPropertySources().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return published;
    }
}
