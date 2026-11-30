package ma.ardalkhair.access.presentation.controller;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import ma.ardalkhair.access.application.port.in.ConfirmationChangementEmail;
import ma.ardalkhair.access.application.port.in.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.application.port.in.VerificationEmailCourant;
import ma.ardalkhair.access.application.port.in.ReauthentificationRequise;
import ma.ardalkhair.access.domain.model.AuthentificationRecente;

import ma.ardalkhair.access.application.port.in.PreparationChangementEmail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChangementEmailController {
    private final PreparationChangementEmail changement;

    private final ConfirmationChangementEmail confirmation;
    private final VerificationEmailCourant verification;

    ChangementEmailController(PreparationChangementEmail changement, ConfirmationChangementEmail confirmation,
                               VerificationEmailCourant verification) {
        this.changement = changement;
        this.confirmation = confirmation;
        this.verification = verification;
    }

    @PostMapping("/api/v1/accounts/me/email-change")
    ActionKeycloak preparer(@AuthenticationPrincipal Jwt jwt) {
        var identite = ComptesPersonnelsController.identite(jwt);
        Instant authentifieLe = exigerAuthentificationRecente(jwt, Instant.now());
        String email = emailAtteste(jwt, identite.subject(), Instant.now());
        return new ActionKeycloak("UPDATE_EMAIL", changement.preparer(identite, authentifieLe, email));
    }

    @PostMapping("/api/v1/accounts/me/email-change/confirm")
    VersionConfirmee confirmer(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DemandeConfirmation demande) {
        var identite = ComptesPersonnelsController.identite(jwt);
        Instant maintenant = Instant.now();
        Instant authentifieLe = exigerAuthentificationRecente(jwt, maintenant);
        String email = emailAtteste(jwt, identite.subject(), maintenant);
        return new VersionConfirmee(confirmation.confirmer(identite, demande.correlationId(), demande.version(),
                email, jwt.getIssuedAt(), authentifieLe));
    }

    private String emailAtteste(Jwt jwt, String sujet, Instant maintenant) {
        Instant emission = jwt.getIssuedAt();
        Instant expiration = jwt.getExpiresAt();
        if (emission == null || emission.isAfter(maintenant) || expiration == null || !expiration.isAfter(maintenant)
                || !(jwt.getClaims().get("email") instanceof String email) || email.isBlank() || email.length() > 320
                || !Boolean.TRUE.equals(jwt.getClaims().get("email_verified"))
                || !verification.confirme(jwt.getTokenValue(), sujet, email)) {
            throw new ConfirmationEmailEnConflit();
        }
        return email;
    }

    private Instant exigerAuthentificationRecente(Jwt jwt, Instant maintenant) {
        Instant authentifieLe;
        try {
            authentifieLe = jwt.getClaimAsInstant("auth_time");
        } catch (IllegalArgumentException exception) {
            throw new ReauthentificationRequise();
        }
        if (!AuthentificationRecente.estValide(authentifieLe, maintenant)) {
            throw new ReauthentificationRequise();
        }
        return authentifieLe;
    }

    record ActionKeycloak(String kcAction, UUID correlationId) {
    }

    record DemandeConfirmation(@NotNull UUID correlationId, @NotNull @PositiveOrZero Long version) {
        @JsonAnySetter
        void refuserChampInattendu(String nom, Object valeur) {
            throw new IllegalArgumentException("Champ de confirmation non autorisé");
        }
    }

    record VersionConfirmee(long version) {
    }
}
