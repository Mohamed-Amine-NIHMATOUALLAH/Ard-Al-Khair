package ma.ardalkhair.access.exceptions;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.exceptions.VersionProfilIncompatible;
import ma.ardalkhair.access.exceptions.FournisseurIdentiteIndisponible;
import ma.ardalkhair.access.exceptions.ReauthentificationRequise;
import ma.ardalkhair.access.exceptions.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.exceptions.ErreurKeycloakTechnique;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class CompteProblemHandler {
    @ExceptionHandler(AccesCompteRefuse.class)
    public ProblemDetail accesRefuse() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès au compte refusé.");
    }

    @ExceptionHandler(VersionProfilIncompatible.class)
    public ProblemDetail versionIncompatible() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Version du profil obsolète.");
    }

    @ExceptionHandler(FournisseurIdentiteIndisponible.class)
    public ProblemDetail fournisseurIndisponible() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Vérification Keycloak indisponible.");
    }

    @ExceptionHandler(ReauthentificationRequise.class)
    public ProblemDetail reauthentification() {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Réauthentification Keycloak requise.");
        probleme.setProperty("code", "REAUTHENTICATION_REQUIRED");
        return probleme;
    }

    @ExceptionHandler(ConfirmationEmailEnConflit.class)
    public ProblemDetail confirmationEmailEnConflit() {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Confirmation de l’email non applicable.");
        probleme.setProperty("code", "EMAIL_CONFIRMATION_CONFLICT");
        return probleme;
    }

    @ExceptionHandler(CompteIntrouvable.class)
    public ProblemDetail compteIntrouvable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Compte métier introuvable.");
    }

    @ExceptionHandler(ErreurKeycloakTechnique.class)
    public ProblemDetail erreurKeycloak(ErreurKeycloakTechnique exception) {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "Le fournisseur d'identité n'a pas pu traiter l'opération technique.");
        probleme.setProperty("code", exception.code());
        return probleme;
    }
}
