package ma.ardalkhair.configserver;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RegexRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration(proxyBeanMethods = false)
class ConfigServerSecurity {

    private static final RegexRequestMatcher CONFIG_READ =
            new RegexRequestMatcher("/[a-z][a-z0-9-]*/[a-z][a-z0-9,-]*(/[a-zA-Z0-9_][a-zA-Z0-9_.-]*)?", "GET");

    @Bean
    SecurityFilterChain configSecurity(HttpSecurity http) {
        RequestMatcher configRead = request -> request.getQueryString() == null
                && CONFIG_READ.matches(request);

        http.authorizeHttpRequests(access -> access
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(new RegexRequestMatcher("/actuator/health", "GET")).permitAll()
                .requestMatchers("/actuator/**", "/internal-config/**", "/encrypt/**", "/decrypt/**", "/error")
                    .denyAll()
                .requestMatchers(configRead).hasRole("CONFIG_CLIENT")
                .anyRequest().denyAll())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(cache -> cache.disable())
            .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    BCryptPasswordEncoder configPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    InMemoryUserDetailsManager configClients(Environment environment, BCryptPasswordEncoder encoder) {
        String username = environment.getRequiredProperty("ardalkhair.config-client.username");
        String password = environment.getRequiredProperty("ardalkhair.config-client.password");
        if (username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Config client credentials must be set");
        }

        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(encoder.encode(password))
                .roles("CONFIG_CLIENT")
                .build());
    }
}
