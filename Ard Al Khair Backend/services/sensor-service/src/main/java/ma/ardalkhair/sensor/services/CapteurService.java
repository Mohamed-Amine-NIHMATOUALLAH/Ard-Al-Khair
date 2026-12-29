package ma.ardalkhair.sensor.services;

import ma.ardalkhair.sensor.entities.CapteurEntity;

import java.util.List;
import java.util.UUID;

/** Interface métier pour la gestion des capteurs. */
public interface CapteurService {
    CapteurEntity creer(String proprietaire, UUID parcelleId, String nom, String type, String unite);
    List<CapteurEntity> lister(String proprietaire);
    CapteurEntity consulter(String proprietaire, UUID id);
    CapteurEntity modifier(String proprietaire, UUID id, String nom, String type, String unite,
                            boolean actif, long version);
    CapteurEntity associer(String proprietaire, UUID id, UUID parcelleId, long version);
    void supprimer(String proprietaire, UUID id);
}
