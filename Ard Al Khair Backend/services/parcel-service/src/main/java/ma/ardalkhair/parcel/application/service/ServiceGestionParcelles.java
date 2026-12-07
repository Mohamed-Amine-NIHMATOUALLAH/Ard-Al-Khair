package ma.ardalkhair.parcel.application.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import ma.ardalkhair.parcel.application.port.in.GestionParcelles;
import ma.ardalkhair.parcel.application.port.in.ParcelleIntrouvable;
import ma.ardalkhair.parcel.application.port.in.VersionParcelleIncompatible;
import ma.ardalkhair.parcel.application.port.out.StockageParcelles;
import ma.ardalkhair.parcel.domain.model.Parcelle;

public class ServiceGestionParcelles implements GestionParcelles {
    private final StockageParcelles stockage;
    private final Clock horloge;

    public ServiceGestionParcelles(StockageParcelles stockage, Clock horloge) {
        this.stockage = stockage;
        this.horloge = horloge;
    }

    @Override public Parcelle creer(String proprietaire, String nom, BigDecimal superficie, String localisation,
                                    BigDecimal latitude, BigDecimal longitude) {
        Instant maintenant = horloge.instant();
        return stockage.enregistrer(new Parcelle(UUID.randomUUID(), proprietaire, nom, superficie, localisation,
                latitude, longitude, maintenant, maintenant, 0));
    }
    @Override public List<Parcelle> lister(String proprietaire) { return stockage.listerParProprietaire(proprietaire); }
    @Override public Parcelle consulter(String proprietaire, UUID id) { return trouver(proprietaire, id); }
    @Override public Parcelle modifier(String proprietaire, UUID id, String nom, BigDecimal superficie,
                                       String localisation, BigDecimal latitude, BigDecimal longitude, long version) {
        Parcelle actuelle = trouver(proprietaire, id);
        if (actuelle.version() != version) throw new VersionParcelleIncompatible();
        return stockage.enregistrer(new Parcelle(id, proprietaire, nom, superficie, localisation, latitude,
                longitude, actuelle.creeLe(), horloge.instant(), actuelle.version()));
    }
    @Override public void supprimer(String proprietaire, UUID id) {
        trouver(proprietaire, id);
        stockage.supprimer(id, proprietaire);
    }
    private Parcelle trouver(String proprietaire, UUID id) {
        return stockage.trouver(id, proprietaire).orElseThrow(ParcelleIntrouvable::new);
    }
}
