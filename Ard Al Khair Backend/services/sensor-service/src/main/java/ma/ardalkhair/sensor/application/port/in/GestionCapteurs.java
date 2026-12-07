package ma.ardalkhair.sensor.application.port.in;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.ardalkhair.sensor.domain.model.Capteur;
import ma.ardalkhair.sensor.domain.model.Mesure;

public interface GestionCapteurs {
    Capteur creer(String proprietaire, UUID parcelleId, String nom, String type, String unite);
    List<Capteur> lister(String proprietaire);
    Capteur consulter(String proprietaire, UUID id);
    Capteur modifier(String proprietaire, UUID id, String nom, String type, String unite, boolean actif, long version);
    void supprimer(String proprietaire, UUID id);
    Mesure enregistrerMesure(String proprietaire, UUID capteurId, BigDecimal valeur, Instant mesureeLe);
    List<Mesure> mesures(String proprietaire, UUID capteurId);
}
