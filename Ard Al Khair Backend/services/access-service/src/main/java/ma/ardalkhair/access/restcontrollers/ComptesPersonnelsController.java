package ma.ardalkhair.access.restcontrollers;

import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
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
import org.springframework.beans.factory.annotation.Value;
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
    private final boolean confirmationCourrielRequise;

    public ComptesPersonnelsController(ComptesPersonnels comptes, VerificationEmailCourant verificationEmail,
            @Value("${ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION:true}") boolean confirmationCourrielRequise) {
        this.comptes = comptes;
        this.verificationEmail = verificationEmail;
        this.confirmationCourrielRequise = confirmationCourrielRequise;
    }

    @PostMapping({"/registration", "/register"})
    public StatutResponse inscrireAgriculteur(@AuthenticationPrincipal Jwt jwt, HttpServletRequest requete) throws IOException {
        if (requete.getInputStream().read() != -1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "LÔÇÖinscription ne prend aucun corps.");
        }
        var identite = identite(jwt);
        var email = jwt.getClaims().get("email");
        var expiration = jwt.getExpiresAt();
        boolean activationAutorisee = !confirmationCourrielRequise || (expiration != null && expiration.isAfter(Instant.now())
                && Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                && email instanceof String adresse && !adresse.isBlank()
                && verificationEmail.confirme(jwt.getTokenValue(), identite.subject(), adresse));
        var compte = comptes.inscrireAgriculteur(identite, activationAutorisee, profilInscription(jwt));
        return new StatutResponse(compte.statut());
    }

    @GetMapping("/me/status")
    StatutResponse statut(@AuthenticationPrincipal Jwt jwt) {
        return new StatutResponse(comptes.consulterStatut(identite(jwt)).statut());
    }

    @GetMapping("/me")
    public ProfilResponse profil(@AuthenticationPrincipal Jwt jwt) {
        var compte = comptes.consulterProfilActif(identite(jwt));
        return ProfilResponse.depuis(compte, jwt);
    }

    private static ProfilPersonnel profilInscription(Jwt jwt) {
        return new ProfilPersonnel(nomInscription(jwt, "family_name"), nomInscription(jwt, "given_name"), null);
    }

    private static String nomInscription(Jwt jwt, String claim) {
        if (!(jwt.getClaims().get(claim) instanceof String valeur)) return null;
        var nom = valeur.strip();
        return nom.isEmpty() || nom.length() > 100 ? null : nom;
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
                          ProfilPersonnel profil, long version, String email) {
        static ProfilResponse depuis(Compte compte, Jwt jwt) {
            var inscrit = profilInscription(jwt);
            var profil = new ProfilPersonnel(
                    compte.profil().nom() == null ? inscrit.nom() : compte.profil().nom(),
                    compte.profil().prenom() == null ? inscrit.prenom() : compte.profil().prenom(),
                    compte.profil().telephone());
            var jwtRole = roleDepuisJwt(jwt);
            return new ProfilResponse(compte.id(), jwtRole != null ? jwtRole : compte.role(), compte.statut(), compte.creeLe(),
                    compte.modifieLe(), profil, compte.version(), jwt.getClaimAsString("email"));
        }

        private static Role roleDepuisJwt(Jwt jwt) {
            if (!(jwt.getClaims().get("realm_access") instanceof Map<?, ?> realm)) return null;
            if (!(realm.get("roles") instanceof Collection<?> roles)) return null;
            if (roles.contains(Role.ADMINISTRATEUR.name())) return Role.ADMINISTRATEUR;
            if (roles.contains(Role.CONSEILLER_AGRICOLE.name())) return Role.CONSEILLER_AGRICOLE;
            return null;
        }
    }
}
