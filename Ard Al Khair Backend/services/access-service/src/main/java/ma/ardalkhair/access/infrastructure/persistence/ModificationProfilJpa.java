package ma.ardalkhair.access.infrastructure.persistence;

import java.time.Clock;

import ma.ardalkhair.access.application.port.in.AccesCompteRefuse;
import ma.ardalkhair.access.application.port.in.ModificationProfilPersonnel;
import ma.ardalkhair.access.application.port.in.VersionProfilIncompatible;
import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.ProfilPersonnel;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class ModificationProfilJpa implements ModificationProfilPersonnel {
    private final CompteRepository repository;

    ModificationProfilJpa(CompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Compte modifier(IdentiteKeycloak identite, ProfilPersonnel profil, long version) {
        int modifie = repository.updateOwnActiveProfile(identite.issuer(), identite.subject(),
                profil.nom(), profil.prenom(), profil.telephone(), version, Clock.systemUTC().instant());
        var compte = repository.findByIssuerAndKeycloakId(identite.issuer(), identite.subject())
                .map(CompteEntity::versDomaine).filter(Compte::estActif)
                .orElseThrow(AccesCompteRefuse::new);
        if (modifie == 0) {
            throw new VersionProfilIncompatible();
        }
        return compte;
    }
}
