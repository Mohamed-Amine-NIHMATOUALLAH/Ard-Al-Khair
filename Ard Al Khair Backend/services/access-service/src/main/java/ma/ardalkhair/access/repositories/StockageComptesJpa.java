package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ma.ardalkhair.access.repositories.StockageComptes;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.entities.CompteEntity;

@Repository
public class StockageComptesJpa implements StockageComptes {
    private final CompteRepository repository;

    StockageComptesJpa(CompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Compte> rechercher(IdentiteKeycloak identite) {
        return repository.findByIssuerAndKeycloakId(identite.issuer(), identite.subject())
                .map(CompteEntity::versDomaine);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Compte insererSiAbsent(Compte compte) {
        var identite = compte.identite();
        repository.insertIfAbsent(compte.id(), identite.issuer(), identite.subject(), compte.role().name(),
                compte.statut().name(), compte.creeLe(), compte.modifieLe(), compte.profil().nom(),
                compte.profil().prenom(), compte.profil().telephone());
        return rechercher(identite).orElseThrow();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Compte activerAgriculteurEnAttente(IdentiteKeycloak identite, Instant maintenant, UUID correlationId) {
        repository.activatePendingFarmer(identite.issuer(), identite.subject(), maintenant, correlationId);
        return rechercher(identite).orElseThrow();
    }
}
