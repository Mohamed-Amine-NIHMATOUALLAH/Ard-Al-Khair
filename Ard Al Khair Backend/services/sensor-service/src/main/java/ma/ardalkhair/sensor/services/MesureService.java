package ma.ardalkhair.sensor.services;

import ma.ardalkhair.sensor.entities.MesureEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Interface métier pour l'enregistrement des mesures. */
public interface MesureService {
    MesureEntity enregistrer(String proprietaire, UUID capteurId, BigDecimal valeur, Instant mesureeLe);
    List<MesureEntity> lister(String proprietaire, UUID capteurId);
}
