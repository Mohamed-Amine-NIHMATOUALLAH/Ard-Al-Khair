package ma.ardalkhair.sensor.application.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.ardalkhair.sensor.application.port.in.CapteurIntrouvable;
import ma.ardalkhair.sensor.application.port.in.GestionCapteurs;
import ma.ardalkhair.sensor.application.port.in.VersionCapteurIncompatible;
import ma.ardalkhair.sensor.application.port.out.StockageCapteurs;
import ma.ardalkhair.sensor.domain.model.Capteur;
import ma.ardalkhair.sensor.domain.model.Mesure;

public class ServiceGestionCapteurs implements GestionCapteurs {
    private final StockageCapteurs stockage; private final Clock horloge;
    public ServiceGestionCapteurs(StockageCapteurs stockage, Clock horloge) { this.stockage = stockage; this.horloge = horloge; }
    public Capteur creer(String proprietaire, UUID parcelleId, String nom, String type, String unite) {
        Instant maintenant = horloge.instant();
        return stockage.enregistrer(new Capteur(UUID.randomUUID(), proprietaire, parcelleId, nom, type, unite, true, maintenant, maintenant, 0));
    }
    public List<Capteur> lister(String proprietaire) { return stockage.lister(proprietaire); }
    public Capteur consulter(String proprietaire, UUID id) { return trouver(proprietaire, id); }
    public Capteur modifier(String proprietaire, UUID id, String nom, String type, String unite, boolean actif, long version) {
        Capteur actuel = trouver(proprietaire, id);
        if (actuel.version() != version) throw new VersionCapteurIncompatible();
        return stockage.enregistrer(new Capteur(id, proprietaire, actuel.parcelleId(), nom, type, unite, actif,
                actuel.creeLe(), horloge.instant(), actuel.version()));
    }
    public void supprimer(String proprietaire, UUID id) { trouver(proprietaire, id); stockage.supprimer(id, proprietaire); }
    public Mesure enregistrerMesure(String proprietaire, UUID capteurId, BigDecimal valeur, Instant mesureeLe) {
        trouver(proprietaire, capteurId);
        return stockage.enregistrerMesure(new Mesure(UUID.randomUUID(), capteurId, valeur, mesureeLe, horloge.instant()));
    }
    public List<Mesure> mesures(String proprietaire, UUID capteurId) { trouver(proprietaire, capteurId); return stockage.mesures(capteurId); }
    private Capteur trouver(String proprietaire, UUID id) { return stockage.trouver(id, proprietaire).orElseThrow(CapteurIntrouvable::new); }
}
