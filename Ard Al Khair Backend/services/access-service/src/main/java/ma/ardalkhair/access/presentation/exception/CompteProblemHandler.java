package ma.ardalkhair.access.presentation.exception;

import ma.ardalkhair.access.application.port.in.AccesCompteRefuse;
import ma.ardalkhair.access.application.port.in.CompteIntrouvable;
import ma.ardalkhair.access.application.port.in.VersionProfilIncompatible;
import ma.ardalkhair.access.application.port.in.FournisseurIdentiteIndisponible;
import ma.ardalkhair.access.application.port.in.ReauthentificationRequise;
import ma.ardalkhair.access.application.port.in.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.application.port.in.ErreurKeycloakTechnique;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class CompteProblemHandler {
    @ExceptionHandler(AccesCompteRefuse.class)
    ProblemDetail accesRefuse() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès au compte refusé.");
    }

    @ExceptionHandler(VersionProfilIncompatible.class)
    ProblemDetail versionIncompatible() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Version du profil obsolète.");
    }

    @ExceptionHandler(FournisseurIdentiteIndisponible.class)
    ProblemDetail fournisseurIndisponible() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Vérification Keycloak indisponible.");
    }

    @ExceptionHandler(ReauthentificationRequise.class)
    ProblemDetail reauthentification() {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Réauthentification Keycloak requise.");
        probleme.setProperty("code", "REAUTHENTICATION_REQUIRED");
        return probleme;
    }

    @ExceptionHandler(ConfirmationEmailEnConflit.class)
    ProblemDetail confirmationEmailEnConflit() {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Confirmation de l’email non applicable.");
        probleme.setProperty("code", "EMAIL_CONFIRMATION_CONFLICT");
        return probleme;
    }

    @ExceptionHandler(CompteIntrouvable.class)
    ProblemDetail compteIntrouvable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Compte métier introuvable.");
    }

    @ExceptionHandler(ErreurKeycloakTechnique.class)
    ProblemDetail erreurKeycloak(ErreurKeycloakTechnique exception) {
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "Le fournisseur d'identité n'a pas pu traiter l'opération technique.");
        probleme.setProperty("code", exception.code());
        return probleme;
    }
}
