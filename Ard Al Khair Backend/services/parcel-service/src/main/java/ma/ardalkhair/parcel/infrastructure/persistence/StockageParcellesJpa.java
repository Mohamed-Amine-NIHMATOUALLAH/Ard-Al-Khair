package ma.ardalkhair.parcel.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.parcel.application.port.out.StockageParcelles;
import ma.ardalkhair.parcel.domain.model.Parcelle;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

@Repository
@Transactional(readOnly = true)
class StockageParcellesJpa implements StockageParcelles {
    private final ParcelleRepository repository;
    StockageParcellesJpa(ParcelleRepository repository) { this.repository = repository; }

    @Override @Transactional public Parcelle enregistrer(Parcelle parcelle) {
        ParcelleEntity entity = repository.findByIdAndProprietaire(parcelle.id(), parcelle.proprietaire())
                .orElseGet(ParcelleEntity::new);
        entity.id = parcelle.id(); entity.proprietaire = parcelle.proprietaire(); entity.name = parcelle.nom();
        entity.superficie = parcelle.superficieHectares(); entity.localisation = parcelle.localisation();
        entity.latitude = parcelle.latitude(); entity.longitude = parcelle.longitude();
        entity.creeLe = parcelle.creeLe(); entity.modifieLe = parcelle.modifieLe();
        return versDomaine(repository.saveAndFlush(entity));
    }
    @Override public List<Parcelle> listerParProprietaire(String proprietaire) {
        return repository.findAllByProprietaireOrderByCreeLeDesc(proprietaire).stream().map(StockageParcellesJpa::versDomaine).toList();
    }
    @Override public Optional<Parcelle> trouver(UUID id, String proprietaire) {
        return repository.findByIdAndProprietaire(id, proprietaire).map(StockageParcellesJpa::versDomaine);
    }
    @Override @Transactional public void supprimer(UUID id, String proprietaire) {
        repository.deleteByIdAndProprietaire(id, proprietaire);
    }
    private static Parcelle versDomaine(ParcelleEntity entity) {
        return new Parcelle(entity.id, entity.proprietaire, entity.name, entity.superficie, entity.localisation,
                entity.latitude, entity.longitude, entity.creeLe, entity.modifieLe, entity.version);
    }
}
