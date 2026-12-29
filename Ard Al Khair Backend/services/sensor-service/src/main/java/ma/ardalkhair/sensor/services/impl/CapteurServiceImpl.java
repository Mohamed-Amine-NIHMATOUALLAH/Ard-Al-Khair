package ma.ardalkhair.sensor.services.impl;

import ma.ardalkhair.sensor.entities.CapteurEntity;
import ma.ardalkhair.sensor.entities.MesureEntity;
import ma.ardalkhair.sensor.exceptions.CapteurIntrouvable;
import ma.ardalkhair.sensor.exceptions.VersionCapteurIncompatible;
import ma.ardalkhair.sensor.repositories.CapteurRepository;
import ma.ardalkhair.sensor.repositories.MesureRepository;
import ma.ardalkhair.sensor.services.CapteurService;
import ma.ardalkhair.sensor.messaging.HistoryEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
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
    private final HistoryEventPublisher publisher;

    public CapteurServiceImpl(CapteurRepository capteurs, MesureRepository mesures, Clock horloge) {
        this.capteurs = capteurs;
        this.mesures = mesures;
        this.horloge = horloge;
        this.publisher = null;
    }

    @Autowired
    public CapteurServiceImpl(CapteurRepository capteurs, MesureRepository mesures, Clock horloge, HistoryEventPublisher publisher) {
        this.capteurs = capteurs;
        this.mesures = mesures;
        this.horloge = horloge;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public CapteurEntity creer(String proprietaire, UUID parcelleId, String nom, String type, String unite) {
        var saved = capteurs.saveAndFlush(CapteurEntity.creer(UUID.randomUUID(), proprietaire, parcelleId, nom, type,
                unite, horloge.instant()));
        if (publisher != null) publisher.publish("SENSOR_CREATED", proprietaire, saved.getId(), parcelleId, "ACTIVE", saved);
        return saved;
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
        var saved = capteurs.saveAndFlush(actuel);
        if (publisher != null) publisher.publish("SENSOR_UPDATED", proprietaire, saved.getId(), saved.getParcelleId(), saved.isActif() ? "ACTIVE" : "INACTIVE", saved);
        return saved;
    }

    @Override
    @Transactional
    public CapteurEntity associer(String proprietaire, UUID id, UUID parcelleId, long version) {
        var actuel = trouver(proprietaire, id);
        if (actuel.getVersion() != version) throw new VersionCapteurIncompatible();
        actuel.associer(parcelleId, horloge.instant());
        var saved = capteurs.saveAndFlush(actuel);
        if (publisher != null) publisher.publish("SENSOR_ASSOCIATION_UPDATED", proprietaire,
                saved.getId(), parcelleId, parcelleId == null ? "UNASSIGNED" : "ASSIGNED", saved);
        return saved;
    }

    @Override
    @Transactional
    public void supprimer(String proprietaire, UUID id) {
        var actuel = trouver(proprietaire, id);
        mesures.deleteAll(mesures.findAllByCapteurIdOrderByMesureeLeDesc(id));
        capteurs.deleteByIdAndProprietaire(id, proprietaire);
        if (publisher != null) publisher.publish("SENSOR_DELETED", proprietaire, id, actuel.getParcelleId(), "DELETED", null);
    }

    private CapteurEntity trouver(String proprietaire, UUID id) {
        return capteurs.findByIdAndProprietaire(id, proprietaire).orElseThrow(CapteurIntrouvable::new);
    }
}
