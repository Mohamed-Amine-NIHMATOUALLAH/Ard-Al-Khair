package ma.ardalkhair.sensor.restcontrollers;

import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.sensor.dtos.request.CreateMeasurementRequest;
import ma.ardalkhair.sensor.dtos.request.CreateSensorRequest;
import ma.ardalkhair.sensor.dtos.request.UpdateSensorRequest;
import ma.ardalkhair.sensor.dtos.response.MeasurementResponse;
import ma.ardalkhair.sensor.dtos.response.SensorResponse;
import ma.ardalkhair.sensor.services.CapteurService;
import ma.ardalkhair.sensor.services.MesureService;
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
@RequestMapping("/api/v1/sensors")
public class CapteursController {
    private final CapteurService capteurs;
    private final MesureService mesures;
    CapteursController(CapteurService capteurs, MesureService mesures) { this.capteurs = capteurs; this.mesures = mesures; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    SensorResponse creer(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateSensorRequest d) {
        return SensorResponse.depuis(capteurs.creer(jwt.getSubject(), d.parcelleId(), d.nom(), d.type(), d.unite()));
    }
    @GetMapping List<SensorResponse> lister(@AuthenticationPrincipal Jwt jwt) {
        return capteurs.lister(jwt.getSubject()).stream().map(SensorResponse::depuis).toList();
    }
    @GetMapping("/{id}") SensorResponse consulter(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return SensorResponse.depuis(capteurs.consulter(jwt.getSubject(), id));
    }
    @PutMapping("/{id}") SensorResponse modifier(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody UpdateSensorRequest d) {
        return SensorResponse.depuis(capteurs.modifier(jwt.getSubject(), id, d.nom(), d.type(), d.unite(),
                d.actif(), d.version()));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) { capteurs.supprimer(jwt.getSubject(), id); }
    @PostMapping("/{id}/measurements") @ResponseStatus(HttpStatus.CREATED)
    MeasurementResponse mesure(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody CreateMeasurementRequest d) {
        return MeasurementResponse.depuis(mesures.enregistrer(jwt.getSubject(), id, d.valeur(), d.mesureeLe()));
    }
    @GetMapping("/{id}/measurements") List<MeasurementResponse> mesures(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        return mesures.lister(jwt.getSubject(), id).stream().map(MeasurementResponse::depuis).toList();
    }
}
