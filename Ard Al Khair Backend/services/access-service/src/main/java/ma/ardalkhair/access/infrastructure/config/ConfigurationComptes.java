package ma.ardalkhair.access.infrastructure.config;

import java.time.Clock;

import ma.ardalkhair.access.application.port.in.ComptesPersonnels;
import ma.ardalkhair.access.application.port.out.StockageComptes;
import ma.ardalkhair.access.application.port.out.AdministrationComptesPort;
import ma.ardalkhair.access.application.port.out.IdentitesKeycloak;
import ma.ardalkhair.access.application.port.in.AdministrationComptes;
import ma.ardalkhair.access.application.service.ServiceComptesPersonnels;
import ma.ardalkhair.access.application.service.ServiceAdministrationComptes;
import ma.ardalkhair.access.application.port.in.SessionsComptes;
import ma.ardalkhair.access.application.service.ServiceSessionsComptes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;

@Configuration(proxyBeanMethods = false)
class ConfigurationComptes {
    @Bean
    ComptesPersonnels comptesPersonnels(StockageComptes comptes) {
        return new ServiceComptesPersonnels(comptes, Clock.systemUTC());
    }

    @Bean
    @ConditionalOnBean(IdentitesKeycloak.class)
    AdministrationComptes administrationComptes(AdministrationComptesPort comptes, IdentitesKeycloak keycloak,
            ma.ardalkhair.access.application.port.out.ReconciliationOutbox outbox) {
        return new ServiceAdministrationComptes(comptes, keycloak, Clock.systemUTC(), outbox);
    }

    @Bean
    @ConditionalOnBean(IdentitesKeycloak.class)
    SessionsComptes sessionsComptes(IdentitesKeycloak keycloak) {
        return new ServiceSessionsComptes(keycloak);
    }
}
