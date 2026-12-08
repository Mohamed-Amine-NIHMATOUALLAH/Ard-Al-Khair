package ma.ardalkhair.discovery;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.cloud.netflix.eureka.server.event.EurekaServerStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component("eurekaRegistry")
class RegistryReadiness implements HealthIndicator {

    private final AtomicBoolean started = new AtomicBoolean();

    @EventListener
    void registryStarted(EurekaServerStartedEvent event) {
        started.set(true);
    }

    @Override
    public Health health() {
        return started.get() ? Health.up().build() : Health.down().build();
    }
}
