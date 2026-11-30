package ma.ardalkhair.access.infrastructure.config;

import java.time.Clock;

import ma.ardalkhair.access.application.port.in.ComptesPersonnels;
import ma.ardalkhair.access.application.port.out.StockageComptes;
import ma.ardalkhair.access.application.service.ServiceComptesPersonnels;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConfigurationComptes {
    @Bean
    ComptesPersonnels comptesPersonnels(StockageComptes comptes) {
        return new ServiceComptesPersonnels(comptes, Clock.systemUTC());
    }
}
