package ma.ardalkhair.sensor.restcontrollers;

import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.sensor.dtos.request.CreateMeasurementRequest;
import ma.ardalkhair.sensor.dtos.request.AssociateSensorRequest;
import ma.ardalkhair.sensor.dtos.request.CreateSensorRequest;
import ma.ardalkhair.sensor.dtos.request.UpdateSensorRequest;
import ma.ardalkhair.sensor.dtos.response.MeasurementResponse;
import ma.ardalkhair.sensor.dtos.response.SensorResponse;
import ma.ardalkhair.sensor.services.CapteurService;
import ma.ardalkhair.sensor.services.MesureService;
import ma.ardalkhair.sensor.services.SensorParcelAuthorization;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
    private final SensorParcelAuthorization parcelAuthorization;
    private final String localSubject;
    CapteursController(CapteurService capteurs, MesureService mesures, SensorParcelAuthorization parcelAuthorization,
            @Value("${sensor.local-subject:00000000-0000-0000-0000-000000000001}") String localSubject) {
        this.capteurs = capteurs; this.mesures = mesures; this.parcelAuthorization = parcelAuthorization;
        this.localSubject = localSubject;
    }
    private String subject(Jwt jwt) { return jwt == null ? localSubject : jwt.getSubject(); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    SensorResponse creer(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateSensorRequest d) {
        parcelAuthorization.assertOwned(d.parcelleId(), jwt);
        return SensorResponse.depuis(capteurs.creer(subject(jwt), d.parcelleId(), d.nom(), d.type(), d.unite()));
    }
    @GetMapping List<SensorResponse> lister(@AuthenticationPrincipal Jwt jwt) {
        return capteurs.lister(subject(jwt)).stream().map(SensorResponse::depuis).toList();
    }
    @GetMapping("/{id}") SensorResponse consulter(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return SensorResponse.depuis(capteurs.consulter(subject(jwt), id));
    }
    @PutMapping("/{id}") SensorResponse modifier(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody UpdateSensorRequest d) {
        return SensorResponse.depuis(capteurs.modifier(subject(jwt), id, d.nom(), d.type(), d.unite(),
                d.actif(), d.version()));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void supprimer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) { capteurs.supprimer(subject(jwt), id); }
    @PatchMapping("/{id}/association")
    SensorResponse associer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody AssociateSensorRequest d) {
        if (d.parcelleId() != null) parcelAuthorization.assertOwned(d.parcelleId(), jwt);
        return SensorResponse.depuis(capteurs.associer(subject(jwt), id, d.parcelleId(), d.version()));
    }
    @PostMapping("/{id}/measurements") @ResponseStatus(HttpStatus.CREATED)
    MeasurementResponse mesure(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody CreateMeasurementRequest d) {
        return MeasurementResponse.depuis(mesures.enregistrer(subject(jwt), id, d.valeur(), d.mesureeLe()));
    }
    @GetMapping("/{id}/measurements") List<MeasurementResponse> mesures(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        return mesures.lister(subject(jwt), id).stream().map(MeasurementResponse::depuis).toList();
    }
}
