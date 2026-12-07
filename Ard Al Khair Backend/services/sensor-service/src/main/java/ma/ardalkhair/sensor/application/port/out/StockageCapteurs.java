package ma.ardalkhair.sensor.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.sensor.domain.model.Capteur;
import ma.ardalkhair.sensor.domain.model.Mesure;

public interface StockageCapteurs {
    Capteur enregistrer(Capteur capteur);
    List<Capteur> lister(String proprietaire);
    Optional<Capteur> trouver(UUID id, String proprietaire);
    void supprimer(UUID id, String proprietaire);
    Mesure enregistrerMesure(Mesure mesure);
    List<Mesure> mesures(UUID capteurId);
}
