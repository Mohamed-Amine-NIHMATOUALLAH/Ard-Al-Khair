package ma.ardalkhair.parcel.services.impl;

import ma.ardalkhair.parcel.entities.ParcelleEntity;
import ma.ardalkhair.parcel.exceptions.ParcelleIntrouvable;
import ma.ardalkhair.parcel.exceptions.VersionParcelleIncompatible;
import ma.ardalkhair.parcel.repositories.ParcelleRepository;
import ma.ardalkhair.parcel.services.ParcelService;
import org.springframework.stereotype.Service;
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

    public ParcelServiceImpl(ParcelleRepository repository, Clock horloge) {
        this.repository = repository;
        this.horloge = horloge;
    }

    @Override
    @Transactional
    public ParcelleEntity creer(String proprietaire, String nom, BigDecimal superficie,
                                 String localisation, BigDecimal latitude, BigDecimal longitude) {
        var entity = ParcelleEntity.creer(UUID.randomUUID(), proprietaire, nom, superficie,
                localisation, latitude, longitude, horloge.instant());
        return repository.saveAndFlush(entity);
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
        return repository.saveAndFlush(entity);
    }

    @Override
    @Transactional
    public void supprimer(String proprietaire, UUID id) {
        trouver(proprietaire, id);
        repository.deleteByIdAndProprietaire(id, proprietaire);
    }

    private ParcelleEntity trouver(String proprietaire, UUID id) {
        return repository.findByIdAndProprietaire(id, proprietaire)
                .orElseThrow(ParcelleIntrouvable::new);
    }
}
