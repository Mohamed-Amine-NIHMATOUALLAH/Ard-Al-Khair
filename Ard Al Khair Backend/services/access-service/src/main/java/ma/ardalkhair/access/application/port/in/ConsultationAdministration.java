package ma.ardalkhair.access.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import ma.ardalkhair.access.domain.model.Droit;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.Role;
import ma.ardalkhair.access.domain.model.StatutCompte;

public interface ConsultationAdministration {
    Page rechercher(IdentiteKeycloak acteur, int page, int taille, StatutCompte statut, Role role, String recherche);

    Ligne compte(IdentiteKeycloak acteur, UUID id);

    List<RoleAvecDroits> roles(IdentiteKeycloak acteur);

    List<Droit> droits(IdentiteKeycloak acteur);

    record Ligne(UUID id, Role role, StatutCompte statut, String nom, String prenom,
                 Instant creeLe, Instant modifieLe) {
    }

    record Page(List<Ligne> comptes, int page, int taille, long total) {
    }

    record RoleAvecDroits(Role role, List<Droit> droits) {
    }
}
