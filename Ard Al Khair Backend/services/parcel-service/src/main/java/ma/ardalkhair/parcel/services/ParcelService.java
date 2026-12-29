package ma.ardalkhair.parcel.services;

import ma.ardalkhair.parcel.dtos.request.UpdateParcelAgronomyRequest;
import ma.ardalkhair.parcel.entities.ParcelleEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Interface métier pour la gestion des parcelles. */
public interface ParcelService {
    ParcelleEntity creer(String proprietaire, String nom, BigDecimal superficie,
                          String localisation, BigDecimal latitude, BigDecimal longitude);
    List<ParcelleEntity> lister(String proprietaire);
    ParcelleEntity consulter(String proprietaire, UUID id);
    ParcelleEntity modifier(String proprietaire, UUID id, String nom, BigDecimal superficie,
                             String localisation, BigDecimal latitude, BigDecimal longitude, long version);
    void supprimer(String proprietaire, UUID id);
    ParcelleEntity modifierCaracteristiquesAgronomiques(String proprietaire, UUID id, UpdateParcelAgronomyRequest req);
}
