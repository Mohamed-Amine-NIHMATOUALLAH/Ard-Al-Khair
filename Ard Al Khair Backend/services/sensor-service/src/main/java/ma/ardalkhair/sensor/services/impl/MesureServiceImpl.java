package ma.ardalkhair.sensor.services.impl;

import ma.ardalkhair.sensor.entities.MesureEntity;
import ma.ardalkhair.sensor.exceptions.CapteurIntrouvable;
import ma.ardalkhair.sensor.repositories.CapteurRepository;
import ma.ardalkhair.sensor.repositories.MesureRepository;
import ma.ardalkhair.sensor.services.MesureService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MesureServiceImpl implements MesureService {

    private final MesureRepository mesures;
    private final CapteurRepository capteurs;
    private final Clock horloge;

    public MesureServiceImpl(MesureRepository mesures, CapteurRepository capteurs, Clock horloge) {
        this.mesures = mesures;
        this.capteurs = capteurs;
        this.horloge = horloge;
    }

    @Override
    @Transactional
    public MesureEntity enregistrer(String proprietaire, UUID capteurId, BigDecimal valeur, Instant mesureeLe) {
        if (capteurs.findByIdAndProprietaire(capteurId, proprietaire).isEmpty())
            throw new CapteurIntrouvable();
        return mesures.saveAndFlush(MesureEntity.creer(UUID.randomUUID(), capteurId, valeur, mesureeLe,
                horloge.instant()));
    }

    @Override
    public List<MesureEntity> lister(String proprietaire, UUID capteurId) {
        if (capteurs.findByIdAndProprietaire(capteurId, proprietaire).isEmpty())
            throw new CapteurIntrouvable();
        return mesures.findAllByCapteurIdOrderByMesureeLeDesc(capteurId);
    }
}
