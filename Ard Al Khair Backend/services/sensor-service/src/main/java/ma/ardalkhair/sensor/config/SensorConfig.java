package ma.ardalkhair.sensor.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SensorConfig {
    @Bean
    Clock horloge() { return Clock.systemUTC(); }

    @Bean
    ObjectMapper objectMapper() { return new ObjectMapper(); }
}
