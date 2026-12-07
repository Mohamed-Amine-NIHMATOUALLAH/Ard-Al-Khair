package ma.ardalkhair.sensor.application;
import static org.assertj.core.api.Assertions.assertThat; import static org.mockito.Mockito.*; import java.math.BigDecimal; import java.time.*; import java.util.*; import ma.ardalkhair.sensor.application.port.out.StockageCapteurs; import ma.ardalkhair.sensor.application.service.ServiceGestionCapteurs; import ma.ardalkhair.sensor.domain.model.Capteur; import org.junit.jupiter.api.*;
class ServiceGestionCapteursTest {
 private final StockageCapteurs stockage=mock(StockageCapteurs.class); private final Clock horloge=Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"),ZoneOffset.UTC); private ServiceGestionCapteurs service;
 @BeforeEach void init(){service=new ServiceGestionCapteurs(stockage,horloge);}
 @Test void creeUnCapteurActif(){when(stockage.enregistrer(any())).thenAnswer(i->i.getArgument(0)); Capteur c=service.creer("u",UUID.randomUUID(),"Humidité","HUMIDITE","%"); assertThat(c.actif()).isTrue();assertThat(c.creeLe()).isEqualTo(horloge.instant());}
 @Test void enregistreUneMesurePourUnCapteurProprietaire(){UUID id=UUID.randomUUID();Capteur c=new Capteur(id,"u",UUID.randomUUID(),"Temp","TEMPERATURE","°C",true,horloge.instant(),horloge.instant(),0);when(stockage.trouver(id,"u")).thenReturn(Optional.of(c));when(stockage.enregistrerMesure(any())).thenAnswer(i->i.getArgument(0));assertThat(service.enregistrerMesure("u",id,BigDecimal.ONE,horloge.instant()).valeur()).isEqualByComparingTo(BigDecimal.ONE);}
}
