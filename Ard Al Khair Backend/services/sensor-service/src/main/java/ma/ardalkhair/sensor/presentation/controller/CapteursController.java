package ma.ardalkhair.sensor.presentation.controller;
import java.math.BigDecimal; import java.time.Instant; import java.util.*; import jakarta.validation.Valid; import jakarta.validation.constraints.*; import ma.ardalkhair.sensor.application.port.in.GestionCapteurs; import ma.ardalkhair.sensor.domain.model.*; import org.springframework.http.*; import org.springframework.security.core.annotation.AuthenticationPrincipal; import org.springframework.security.oauth2.jwt.Jwt; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/sensors") class CapteursController {
 private final GestionCapteurs capteurs; CapteursController(GestionCapteurs capteurs){this.capteurs=capteurs;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) ReponseCapteur creer(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody DemandeCreation d){return ReponseCapteur.depuis(capteurs.creer(jwt.getSubject(),d.parcelleId(),d.nom(),d.type(),d.unite()));}
 @GetMapping List<ReponseCapteur> lister(@AuthenticationPrincipal Jwt jwt){return capteurs.lister(jwt.getSubject()).stream().map(ReponseCapteur::depuis).toList();}
 @GetMapping("/{id}") ReponseCapteur consulter(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return ReponseCapteur.depuis(capteurs.consulter(jwt.getSubject(),id));}
 @PutMapping("/{id}") ReponseCapteur modifier(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody DemandeModification d){return ReponseCapteur.depuis(capteurs.modifier(jwt.getSubject(),id,d.nom(),d.type(),d.unite(),d.actif(),d.version()));}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) void supprimer(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){capteurs.supprimer(jwt.getSubject(),id);}
 @PostMapping("/{id}/measurements") @ResponseStatus(HttpStatus.CREATED) ReponseMesure mesure(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody DemandeMesure d){return ReponseMesure.depuis(capteurs.enregistrerMesure(jwt.getSubject(),id,d.valeur(),d.mesureeLe()));}
 @GetMapping("/{id}/measurements") List<ReponseMesure> mesures(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return capteurs.mesures(jwt.getSubject(),id).stream().map(ReponseMesure::depuis).toList();}
 record DemandeCreation(@NotNull UUID parcelleId,@NotBlank @Size(max=120) String nom,@NotBlank @Size(max=40) String type,@NotBlank @Size(max=20) String unite){}
 record DemandeModification(@NotBlank @Size(max=120) String nom,@NotBlank @Size(max=40) String type,@NotBlank @Size(max=20) String unite,boolean actif,@NotNull @PositiveOrZero Long version){}
 record DemandeMesure(@NotNull BigDecimal valeur,@NotNull Instant mesureeLe){}
 record ReponseCapteur(UUID id,UUID parcelleId,String nom,String type,String unite,boolean actif,Instant creeLe,Instant modifieLe,long version){static ReponseCapteur depuis(Capteur c){return new ReponseCapteur(c.id(),c.parcelleId(),c.nom(),c.type(),c.unite(),c.actif(),c.creeLe(),c.modifieLe(),c.version());}}
 record ReponseMesure(UUID id,UUID capteurId,BigDecimal valeur,Instant mesureeLe,Instant creeeLe){static ReponseMesure depuis(Mesure m){return new ReponseMesure(m.id(),m.capteurId(),m.valeur(),m.mesureeLe(),m.creeeLe());}}
}
