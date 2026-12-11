package ma.ardalkhair.access.repositories;

import java.time.Clock;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.ModificationProfilPersonnel;
import ma.ardalkhair.access.exceptions.VersionProfilIncompatible;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.entities.CompteEntity;

@Repository
public class ModificationProfilJpa implements ModificationProfilPersonnel {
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
