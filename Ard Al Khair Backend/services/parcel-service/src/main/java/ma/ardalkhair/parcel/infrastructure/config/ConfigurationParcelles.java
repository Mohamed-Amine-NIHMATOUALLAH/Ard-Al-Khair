package ma.ardalkhair.parcel.infrastructure.config;

import java.time.Clock;
import ma.ardalkhair.parcel.application.port.in.GestionParcelles;
import ma.ardalkhair.parcel.application.port.out.StockageParcelles;
import ma.ardalkhair.parcel.application.service.ServiceGestionParcelles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConfigurationParcelles {
    @Bean GestionParcelles gestionParcelles(StockageParcelles stockage) {
        return new ServiceGestionParcelles(stockage, Clock.systemUTC());
    }
}
