package ma.ardalkhair.access.restcontrollers;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.ardalkhair.access.services.ModificationProfilPersonnel;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ModificationProfilController {
    private final ModificationProfilPersonnel profils;

    public ModificationProfilController(ModificationProfilPersonnel profils) {
        this.profils = profils;
    }

    @PatchMapping("/api/v1/accounts/me")
    ComptesPersonnelsController.ProfilResponse modifier(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody Demande demande) {
        if (demande.version() == null || demande.version() < 0
                || (demande.nom() == null && demande.prenom() == null && demande.telephone() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Version et champ personnel requis.");
        }
        var modification = new ProfilPersonnel(strip(demande.nom()), strip(demande.prenom()), strip(demande.telephone()));
        var compte = profils.modifier(ComptesPersonnelsController.identite(jwt), modification, demande.version());
        return ComptesPersonnelsController.ProfilResponse.depuis(compte, jwt);
    }

    private static String strip(String value) {
        return value == null ? null : value.strip();
    }

    public record Demande(
            @Size(max = 100) @Pattern(regexp = ".*\\S.*") String nom,
            @Size(max = 100) @Pattern(regexp = ".*\\S.*") String prenom,
            @Pattern(regexp = "\\+?[0-9][0-9 ()-]{5,31}") String telephone,
            Long version) {
        @JsonAnySetter
        void champNonAutorise(String nom, Object valeur) {
            throw new IllegalArgumentException("Champ non autorisé dans la modification du profil");
        }
    }
}
