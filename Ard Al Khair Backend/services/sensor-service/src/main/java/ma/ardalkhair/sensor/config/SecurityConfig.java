package ma.ardalkhair.sensor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(c -> c.disable())
                .authorizeHttpRequests(r -> {
                    r.requestMatchers("/actuator/health").permitAll();
                    r.requestMatchers("/actuator/prometheus").hasAuthority("SCOPE_metrics");
                    r.anyRequest().authenticated();
                }).oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));
        return http.build();
    }

}
