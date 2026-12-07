package ma.ardalkhair.parcel.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.parcel.domain.model.Parcelle;

public interface StockageParcelles {
    Parcelle enregistrer(Parcelle parcelle);
    List<Parcelle> listerParProprietaire(String proprietaire);
    Optional<Parcelle> trouver(UUID id, String proprietaire);
    void supprimer(UUID id, String proprietaire);
}
