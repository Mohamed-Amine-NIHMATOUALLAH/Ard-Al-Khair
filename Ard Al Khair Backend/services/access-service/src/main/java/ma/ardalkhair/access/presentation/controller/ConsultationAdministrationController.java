package ma.ardalkhair.access.presentation.controller;

import java.util.List;
import java.util.UUID;

import ma.ardalkhair.access.application.port.in.AccesCompteRefuse;
import ma.ardalkhair.access.application.port.in.ConsultationAdministration;
import ma.ardalkhair.access.domain.model.Droit;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import org.springframework.beans.factory.annotation.Value;
import ma.ardalkhair.access.domain.model.Role;
import ma.ardalkhair.access.domain.model.StatutCompte;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ConsultationAdministrationController {
    private final ConsultationAdministration administration;
    private final String acrMfa;

    ConsultationAdministrationController(ConsultationAdministration administration,
            @Value("${ACCESS_ADMIN_MFA_ACR:ard-admin-mfa}") String acrMfa) {
        if (!acrMfa.matches("[A-Za-z][A-Za-z0-9._-]{2,63}")) {
            throw new IllegalArgumentException("Le niveau MFA d'administration doit être dédié.");
        }
        this.administration = administration;
        this.acrMfa = acrMfa;
    }

    private IdentiteKeycloak acteur(Jwt jwt) {
        if (!acrMfa.equals(jwt.getClaims().get("acr"))) {
            throw new AccesCompteRefuse();
        }
        return ComptesPersonnelsController.identite(jwt);
    }

    @GetMapping("/api/v1/accounts")
    ConsultationAdministration.Page rechercher(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int taille,
            @RequestParam(required = false) StatutCompte statut, @RequestParam(required = false) Role role,
            @RequestParam(defaultValue = "") String recherche) {
        if (page < 0 || taille < 1 || taille > 100 || (long) page * taille > Integer.MAX_VALUE
                || recherche.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paramètres de recherche invalides.");
        }
        return administration.rechercher(acteur(jwt), page, taille, statut, role,
                recherche.strip());
    }

    @GetMapping("/api/v1/accounts/{id}")
    ConsultationAdministration.Ligne compte(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return administration.compte(acteur(jwt), id);
    }

    @GetMapping("/api/v1/roles")
    List<ConsultationAdministration.RoleAvecDroits> roles(@AuthenticationPrincipal Jwt jwt) {
        return administration.roles(acteur(jwt));
    }

    @GetMapping("/api/v1/permissions")
    List<Droit> droits(@AuthenticationPrincipal Jwt jwt) {
        return administration.droits(acteur(jwt));
    }
}
