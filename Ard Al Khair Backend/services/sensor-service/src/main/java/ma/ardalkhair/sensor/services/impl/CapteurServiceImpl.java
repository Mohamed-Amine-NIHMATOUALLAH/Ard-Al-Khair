package ma.ardalkhair.sensor.services.impl;

import ma.ardalkhair.sensor.entities.CapteurEntity;
import ma.ardalkhair.sensor.entities.MesureEntity;
import ma.ardalkhair.sensor.exceptions.CapteurIntrouvable;
import ma.ardalkhair.sensor.exceptions.VersionCapteurIncompatible;
import ma.ardalkhair.sensor.repositories.CapteurRepository;
import ma.ardalkhair.sensor.repositories.MesureRepository;
import ma.ardalkhair.sensor.services.CapteurService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CapteurServiceImpl implements CapteurService {

    private final CapteurRepository capteurs;
    private final MesureRepository mesures;
    private final Clock horloge;

    public CapteurServiceImpl(CapteurRepository capteurs, MesureRepository mesures, Clock horloge) {
        this.capteurs = capteurs;
        this.mesures = mesures;
        this.horloge = horloge;
    }

    @Override
    @Transactional
    public CapteurEntity creer(String proprietaire, UUID parcelleId, String nom, String type, String unite) {
        return capteurs.saveAndFlush(CapteurEntity.creer(UUID.randomUUID(), proprietaire, parcelleId, nom, type,
                unite, horloge.instant()));
    }

    @Override
    public List<CapteurEntity> lister(String proprietaire) {
        return capteurs.findAllByProprietaireOrderByCreeLeDesc(proprietaire);
    }

    @Override
    public CapteurEntity consulter(String proprietaire, UUID id) {
        return trouver(proprietaire, id);
    }

    @Override
    @Transactional
    public CapteurEntity modifier(String proprietaire, UUID id, String nom, String type, String unite,
                                   boolean actif, long version) {
        var actuel = trouver(proprietaire, id);
        if (actuel.getVersion() != version) throw new VersionCapteurIncompatible();
        actuel.modifier(nom, type, unite, actif, horloge.instant());
        return capteurs.saveAndFlush(actuel);
    }

    @Override
    @Transactional
    public void supprimer(String proprietaire, UUID id) {
        trouver(proprietaire, id);
        mesures.deleteAll(mesures.findAllByCapteurIdOrderByMesureeLeDesc(id));
        capteurs.deleteByIdAndProprietaire(id, proprietaire);
    }

    private CapteurEntity trouver(String proprietaire, UUID id) {
        return capteurs.findByIdAndProprietaire(id, proprietaire).orElseThrow(CapteurIntrouvable::new);
    }
}
