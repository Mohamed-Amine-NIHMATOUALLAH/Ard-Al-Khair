package ma.ardalkhair.parcel.services.impl;

import ma.ardalkhair.parcel.dtos.request.UpdateParcelAgronomyRequest;
import ma.ardalkhair.parcel.entities.ParcelleEntity;
import ma.ardalkhair.parcel.exceptions.ParcelleIntrouvable;
import ma.ardalkhair.parcel.exceptions.VersionParcelleIncompatible;
import ma.ardalkhair.parcel.repositories.ParcelleRepository;
import ma.ardalkhair.parcel.services.ParcelService;
import ma.ardalkhair.parcel.messaging.HistoryEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ParcelServiceImpl implements ParcelService {

    private final ParcelleRepository repository;
    private final Clock horloge;
    private final HistoryEventPublisher publisher;

    public ParcelServiceImpl(ParcelleRepository repository, Clock horloge) {
        this.repository = repository;
        this.horloge = horloge;
        this.publisher = null;
    }

    @Autowired
    public ParcelServiceImpl(ParcelleRepository repository, Clock horloge, HistoryEventPublisher publisher) {
        this.repository = repository;
        this.horloge = horloge;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public ParcelleEntity creer(String proprietaire, String nom, BigDecimal superficie,
                                 String localisation, BigDecimal latitude, BigDecimal longitude) {
        var entity = ParcelleEntity.creer(UUID.randomUUID(), proprietaire, nom, superficie,
                localisation, latitude, longitude, horloge.instant());
        var saved = repository.saveAndFlush(entity);
        if (publisher != null) publisher.publish("PARCEL_CREATED", proprietaire, saved.getId(), saved.getId(), "ACTIVE", saved);
        return saved;
    }

    @Override
    public List<ParcelleEntity> lister(String proprietaire) {
        return repository.findAllByProprietaireOrderByCreeLeDesc(proprietaire);
    }

    @Override
    public ParcelleEntity consulter(String proprietaire, UUID id) {
        return trouver(proprietaire, id);
    }

    @Override
    @Transactional
    public ParcelleEntity modifier(String proprietaire, UUID id, String nom, BigDecimal superficie,
                                    String localisation, BigDecimal latitude, BigDecimal longitude, long version) {
        var entity = trouver(proprietaire, id);
        if (entity.getVersion() != version) throw new VersionParcelleIncompatible();
        entity.modifier(nom, superficie, localisation, latitude, longitude, horloge.instant());
        var saved = repository.saveAndFlush(entity);
        if (publisher != null) publisher.publish("PARCEL_UPDATED", proprietaire, saved.getId(), saved.getId(), "ACTIVE", saved);
        return saved;
    }

    @Override
    @Transactional
    public void supprimer(String proprietaire, UUID id) {
        trouver(proprietaire, id);
        repository.deleteByIdAndProprietaire(id, proprietaire);
        if (publisher != null) publisher.publish("PARCEL_DELETED", proprietaire, id, id, "DELETED", null);
    }

    @Override
    @Transactional
    public ParcelleEntity modifierCaracteristiquesAgronomiques(String proprietaire, UUID id, UpdateParcelAgronomyRequest req) {
        var entity = trouver(proprietaire, id);
        entity.modifierCaracteristiquesAgronomiques(
            req.cropType(), req.growthStage(), req.soilType(),
            req.fieldCapacityM3M3(), req.permanentWiltingPointM3M3(),
            req.rootDepthM(), req.depletionFraction(), req.cropCoefficient(),
            req.irrigationMethod(), req.irrigationEfficiency(),
            req.flowRateM3H(), req.irrigationConstraintsJson(),
            horloge.instant()
        );
        var saved = repository.saveAndFlush(entity);
        if (publisher != null) publisher.publish("PARCEL_AGRONOMY_UPDATED", proprietaire, saved.getId(), saved.getId(), "ACTIVE", saved);
        return saved;
    }

    private ParcelleEntity trouver(String proprietaire, UUID id) {
        return repository.findByIdAndProprietaire(id, proprietaire)
                .orElseThrow(ParcelleIntrouvable::new);
    }
}
