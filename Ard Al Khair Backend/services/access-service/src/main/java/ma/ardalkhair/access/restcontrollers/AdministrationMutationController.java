package ma.ardalkhair.access.restcontrollers;

import java.util.UUID;
import ma.ardalkhair.access.services.AdministrationComptes;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@RestController
@Validated
@ConditionalOnBean(AdministrationComptes.class)
public class AdministrationMutationController {
    private final AdministrationComptes administration;
    private final String acrMfa;

    public AdministrationMutationController(AdministrationComptes administration,
            @Value("${ACCESS_ADMIN_MFA_ACR:ard-admin-mfa}") String acrMfa) {
        this.administration = administration;
        this.acrMfa = acrMfa;
    }

    @PostMapping("/api/v1/accounts/advisors")
    @ResponseStatus(HttpStatus.CREATED)
    public CompteResponse conseiller(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Demande request) {
        return response(administration.creerConseiller(acteur(jwt), request.demande()));
    }

    @PostMapping("/api/v1/accounts/administrators")
    @ResponseStatus(HttpStatus.CREATED)
    CompteResponse administrateur(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Demande request) {
        return response(administration.creerAdministrateur(acteur(jwt), request.demande()));
    }

    @PostMapping("/api/v1/accounts/{id}/{operation}")
    CompteResponse statut(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                           @PathVariable String operation) {
        var cible = switch (operation) {
            case "activate", "reactivate", "unblock" -> StatutCompte.ACTIF;
            case "block" -> StatutCompte.BLOQUE;
            case "disable" -> StatutCompte.DESACTIVE;
            default -> throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        return response(administration.transitionner(acteur(jwt), id, cible));
    }

    @PostMapping("/api/v1/accounts/{id}/roles/{role}")
    CompteResponse role(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                         @PathVariable Role role) {
        return response(administration.attribuerRole(acteur(jwt), id, role));
    }

    @DeleteMapping("/api/v1/accounts/{id}/roles")
    CompteResponse retirerRole(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return response(administration.retirerRole(acteur(jwt), id));
    }

    @DeleteMapping("/api/v1/accounts/{id}/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sessions(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        administration.revoquerSessions(acteur(jwt), id);
    }

    private IdentiteKeycloak acteur(Jwt jwt) {
        if (jwt == null || jwt.getClaims().get("acr") == null) {
            throw new AccesCompteRefuse();
        }
        return ComptesPersonnelsController.identite(jwt);
    }

    private CompteResponse response(Compte c) {
        return new CompteResponse(c.id(), c.identite().subject(), c.role(), c.statut(), c.version());
    }

    public record Demande(@NotBlank @Email String email, String nom, String prenom) {
        AdministrationComptes.DemandeCreation demande() {
            return new AdministrationComptes.DemandeCreation(email, nom, prenom);
        }
    }

    public record CompteResponse(UUID id, String keycloakId, Role role, StatutCompte statut, long version) {}
}
