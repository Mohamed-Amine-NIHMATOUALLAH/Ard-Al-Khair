package ma.ardalkhair.sensor.infrastructure.config;
import java.time.Clock;
import ma.ardalkhair.sensor.application.port.in.GestionCapteurs;
import ma.ardalkhair.sensor.application.port.out.StockageCapteurs;
import ma.ardalkhair.sensor.application.service.ServiceGestionCapteurs;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration(proxyBeanMethods = false)
class ConfigurationCapteurs { @Bean GestionCapteurs gestionCapteurs(StockageCapteurs stockage) { return new ServiceGestionCapteurs(stockage, Clock.systemUTC()); } }
