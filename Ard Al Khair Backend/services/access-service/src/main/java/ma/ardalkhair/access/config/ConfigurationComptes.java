package ma.ardalkhair.access.config;

import java.time.Clock;

import ma.ardalkhair.access.services.ComptesPersonnels;
import ma.ardalkhair.access.repositories.StockageComptes;
import ma.ardalkhair.access.repositories.AdministrationComptesPort;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.services.AdministrationComptes;
import ma.ardalkhair.access.services.impl.ServiceComptesPersonnels;
import ma.ardalkhair.access.services.impl.ServiceAdministrationComptes;
import ma.ardalkhair.access.services.SessionsComptes;
import ma.ardalkhair.access.services.impl.ServiceSessionsComptes;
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
            ma.ardalkhair.access.repositories.ReconciliationOutbox outbox) {
        return new ServiceAdministrationComptes(comptes, keycloak, Clock.systemUTC(), outbox);
    }

    @Bean
    @ConditionalOnBean(IdentitesKeycloak.class)
    SessionsComptes sessionsComptes(IdentitesKeycloak keycloak) {
        return new ServiceSessionsComptes(keycloak);
    }
}
