package ma.ardalkhair.parcel.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import ma.ardalkhair.parcel.domain.model.Parcelle;

public interface GestionParcelles {
    Parcelle creer(String proprietaire, String nom, BigDecimal superficieHectares, String localisation,
                   BigDecimal latitude, BigDecimal longitude);
    List<Parcelle> lister(String proprietaire);
    Parcelle consulter(String proprietaire, UUID id);
    Parcelle modifier(String proprietaire, UUID id, String nom, BigDecimal superficieHectares,
                      String localisation, BigDecimal latitude, BigDecimal longitude, long version);
    void supprimer(String proprietaire, UUID id);
}
