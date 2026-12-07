package ma.ardalkhair.sensor.domain;
import static org.assertj.core.api.Assertions.assertThatThrownBy; import java.time.Instant; import java.util.UUID; import ma.ardalkhair.sensor.domain.model.Capteur; import org.junit.jupiter.api.Test;
class CapteurTest { @Test void refuseLesDonneesIncompletes(){assertThatThrownBy(()->new Capteur(UUID.randomUUID(),"u",null,"Sol","HUMIDITE","%",true,Instant.now(),Instant.now(),0)).isInstanceOf(IllegalArgumentException.class);} }
