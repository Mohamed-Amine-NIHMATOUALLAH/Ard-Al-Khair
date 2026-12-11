package ma.ardalkhair.access.restcontrollers;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.ComptesPersonnels;
import ma.ardalkhair.access.services.VerificationEmailCourant;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/accounts")
public class ComptesPersonnelsController {
    private final ComptesPersonnels comptes;

    private final VerificationEmailCourant verificationEmail;

    ComptesPersonnelsController(ComptesPersonnels comptes, VerificationEmailCourant verificationEmail) {
        this.comptes = comptes;
        this.verificationEmail = verificationEmail;
    }

    @PostMapping({"/registration", "/register"})
    StatutResponse inscrireAgriculteur(@AuthenticationPrincipal Jwt jwt, HttpServletRequest requete) throws IOException {
        if (requete.getInputStream().read() != -1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "LÔÇÖinscription ne prend aucun corps.");
        }
        var identite = identite(jwt);
        var email = jwt.getClaims().get("email");
        var expiration = jwt.getExpiresAt();
        boolean emailVerifie = expiration != null && expiration.isAfter(Instant.now())
                && Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                && email instanceof String adresse && !adresse.isBlank()
                && verificationEmail.confirme(jwt.getTokenValue(), identite.subject(), adresse);
        var compte = comptes.inscrireAgriculteur(identite, emailVerifie);
        return new StatutResponse(compte.statut());
    }

    @GetMapping("/me/status")
    StatutResponse statut(@AuthenticationPrincipal Jwt jwt) {
        return new StatutResponse(comptes.consulterStatut(identite(jwt)).statut());
    }

    @GetMapping("/me")
    ProfilResponse profil(@AuthenticationPrincipal Jwt jwt) {
        var compte = comptes.consulterProfilActif(identite(jwt));
        return ProfilResponse.depuis(compte);
    }

    static IdentiteKeycloak identite(Jwt jwt) {
        if (!"ard-frontend".equals(jwt.getClaimAsString("azp"))) {
            throw new AccesCompteRefuse();
        }
        try {
            return new IdentiteKeycloak(jwt.getClaimAsString("iss"), jwt.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new AccesCompteRefuse();
        }
    }

    record StatutResponse(StatutCompte statut) {
    }

    record ProfilResponse(UUID id, Role role, StatutCompte statut, Instant creeLe, Instant modifieLe,
                          ProfilPersonnel profil, long version) {
        static ProfilResponse depuis(Compte compte) {
            return new ProfilResponse(compte.id(), compte.role(), compte.statut(), compte.creeLe(),
                    compte.modifieLe(), compte.profil(), compte.version());
        }
    }
}