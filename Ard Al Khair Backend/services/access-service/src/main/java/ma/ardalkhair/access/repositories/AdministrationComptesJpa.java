package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.repositories.AdministrationComptesPort;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.Droit;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.entities.CompteEntity;

@Repository
@Transactional(isolation = Isolation.READ_COMMITTED)
public class AdministrationComptesJpa implements AdministrationComptesPort {
    private final CompteRepository repository;

    AdministrationComptesJpa(CompteRepository repository) { this.repository = repository; }

    @Override
    public Compte creer(UUID id, IdentiteKeycloak identite, Role role, String nom, String prenom, Instant maintenant, UUID correlation) {
        repository.createAdministrativeAccount(id, identite.issuer(), identite.subject(), role.name(), nom, prenom, maintenant, correlation);
        return repository.findByIssuerAndKeycloakId(identite.issuer(), identite.subject())
                .map(CompteEntity::versDomaine).orElseThrow(CompteIntrouvable::new);
    }

    @Override
    public Compte changerStatut(IdentiteKeycloak acteur, UUID id, StatutCompte cible, Instant maintenant, UUID correlation) {
        repository.updateAdministrativeStatus(id, cible.name(), maintenant, acteur.issuer(), acteur.subject(), correlation);
        return rechercher(id);
    }

    @Override
    public Compte changerRole(IdentiteKeycloak acteur, UUID id, Role cible, Instant maintenant, UUID correlation) {
        repository.updateAdministrativeRole(id, cible.name(), maintenant, acteur.issuer(), acteur.subject(), correlation);
        return rechercher(id);
    }

    @Override public Compte rechercher(UUID id) {
        return repository.findById(id).map(CompteEntity::versDomaine).orElse(null);
    }

    @Override public boolean autorise(IdentiteKeycloak acteur, Droit droit) {
        return repository.findByIssuerAndKeycloakId(acteur.issuer(), acteur.subject())
                .map(CompteEntity::versDomaine).filter(droit::autorisePour).isPresent();
    }
}
