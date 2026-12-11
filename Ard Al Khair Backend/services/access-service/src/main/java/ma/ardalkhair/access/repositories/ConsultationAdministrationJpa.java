package ma.ardalkhair.access.repositories;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.services.ConsultationAdministration;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.Droit;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.entities.CompteEntity;

@Repository
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ConsultationAdministrationJpa implements ConsultationAdministration {
    private final CompteRepository repository;

    ConsultationAdministrationJpa(CompteRepository repository) {
        this.repository = repository;
    }

    @Override
    public Page rechercher(IdentiteKeycloak acteur, int page, int taille, StatutCompte statut, Role role, String recherche) {
        exiger(acteur, Droit.ACCOUNT_LIST);
        var pagination = PageRequest.of(page, taille, Sort.by("createdAt", "id").descending());
        var resultats = repository.rechercherAdministration(statut, role, recherche, pagination);
        return new Page(resultats.stream().map(CompteEntity::versDomaine).map(this::ligne).toList(),
                page, taille, resultats.getTotalElements());
    }

    @Override
    public Ligne compte(IdentiteKeycloak acteur, UUID id) {
        exiger(acteur, Droit.ACCOUNT_READ);
        return repository.findById(id).map(CompteEntity::versDomaine).map(this::ligne)
                .orElseThrow(CompteIntrouvable::new);
    }

    @Override
    public List<RoleAvecDroits> roles(IdentiteKeycloak acteur) {
        exiger(acteur, Droit.ROLE_READ);
        return Arrays.stream(Role.values()).map(role -> new RoleAvecDroits(role, Droit.pour(role))).toList();
    }

    @Override
    public List<Droit> droits(IdentiteKeycloak acteur) {
        exiger(acteur, Droit.PERMISSION_READ);
        return List.of(Droit.values());
    }

    private void exiger(IdentiteKeycloak acteur, Droit droit) {
        boolean autorise = repository.findByIssuerAndKeycloakId(acteur.issuer(), acteur.subject())
                .map(CompteEntity::versDomaine).filter(droit::autorisePour).isPresent();
        if (!autorise) {
            throw new AccesCompteRefuse();
        }
    }

    private Ligne ligne(Compte c) {
        return new Ligne(c.id(), c.role(), c.statut(), c.profil().nom(), c.profil().prenom(), c.creeLe(), c.modifieLe());
    }
}
