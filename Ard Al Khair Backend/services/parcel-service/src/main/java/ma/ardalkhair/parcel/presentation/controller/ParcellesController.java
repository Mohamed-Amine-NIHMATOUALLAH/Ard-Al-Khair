package ma.ardalkhair.parcel.presentation.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.ardalkhair.parcel.application.port.in.GestionParcelles;
import ma.ardalkhair.parcel.domain.model.Parcelle;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/parcels")
class ParcellesController {
    private final GestionParcelles parcelles;
    ParcellesController(GestionParcelles parcelles) { this.parcelles = parcelles; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    ReponseParcelle creer(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DemandeParcelle demande) {
        return ReponseParcelle.depuis(parcelles.creer(proprietaire(jwt), demande.nom(), demande.superficieHectares(),
                demande.localisation(), demande.latitude(), demande.longitude()));
    }
    @GetMapping List<ReponseParcelle> lister(@AuthenticationPrincipal Jwt jwt) {
        return parcelles.lister(proprietaire(jwt)).stream().map(ReponseParcelle::depuis).toList();
    }
    @GetMapping("/{id}") ReponseParcelle consulter(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ReponseParcelle.depuis(parcelles.consulter(proprietaire(jwt), id));
    }
    @PutMapping("/{id}") ReponseParcelle modifier(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody DemandeModification demande) {
        return ReponseParcelle.depuis(parcelles.modifier(proprietaire(jwt), id, demande.nom(), demande.superficieHectares(),
                demande.localisation(), demande.latitude(), demande.longitude(), demande.version()));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) { parcelles.supprimer(proprietaire(jwt), id); }

    private static String proprietaire(Jwt jwt) { return jwt.getSubject(); }

    record DemandeParcelle(@NotBlank @Size(max = 120) String nom,
            @NotNull @Positive @Digits(integer = 8, fraction = 4) BigDecimal superficieHectares,
            @NotBlank @Size(max = 160) String localisation,
            @DecimalMin("-90.0") @jakarta.validation.constraints.DecimalMax("90.0") @Digits(integer = 3, fraction = 6) BigDecimal latitude,
            @DecimalMin("-180.0") @jakarta.validation.constraints.DecimalMax("180.0") @Digits(integer = 3, fraction = 6) BigDecimal longitude) {
        @AssertTrue(message = "Latitude et longitude doivent être fournies ensemble.")
        public boolean isCoordinatePairValid() { return (latitude == null) == (longitude == null); }
    }
    record DemandeModification(@NotBlank @Size(max = 120) String nom,
            @NotNull @Positive @Digits(integer = 8, fraction = 4) BigDecimal superficieHectares,
            @NotBlank @Size(max = 160) String localisation,
            @DecimalMin("-90.0") @jakarta.validation.constraints.DecimalMax("90.0") @Digits(integer = 3, fraction = 6) BigDecimal latitude,
            @DecimalMin("-180.0") @jakarta.validation.constraints.DecimalMax("180.0") @Digits(integer = 3, fraction = 6) BigDecimal longitude,
            @NotNull @PositiveOrZero Long version) {
        @AssertTrue(message = "Latitude et longitude doivent être fournies ensemble.")
        public boolean isCoordinatePairValid() { return (latitude == null) == (longitude == null); }
    }
    record ReponseParcelle(UUID id, String nom, BigDecimal superficieHectares, String localisation,
            BigDecimal latitude, BigDecimal longitude, Instant creeLe, Instant modifieLe, long version) {
        static ReponseParcelle depuis(Parcelle parcelle) {
            return new ReponseParcelle(parcelle.id(), parcelle.nom(), parcelle.superficieHectares(), parcelle.localisation(),
                    parcelle.latitude(), parcelle.longitude(), parcelle.creeLe(), parcelle.modifieLe(), parcelle.version());
        }
    }
}
