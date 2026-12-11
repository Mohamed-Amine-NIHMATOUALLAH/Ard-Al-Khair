package ma.ardalkhair.sensor.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SensorConfig {
    @Bean
    Clock horloge() { return Clock.systemUTC(); }
}
