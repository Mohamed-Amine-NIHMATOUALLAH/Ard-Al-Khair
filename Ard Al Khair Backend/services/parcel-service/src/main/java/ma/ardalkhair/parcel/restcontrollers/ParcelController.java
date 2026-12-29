package ma.ardalkhair.parcel.restcontrollers;

import jakarta.validation.Valid;
import ma.ardalkhair.parcel.dtos.request.CreateParcelRequest;
import ma.ardalkhair.parcel.dtos.request.UpdateParcelRequest;
import ma.ardalkhair.parcel.dtos.request.UpdateParcelAgronomyRequest;
import ma.ardalkhair.parcel.dtos.response.ParcelResponse;
import ma.ardalkhair.parcel.services.ParcelService;import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/parcels")
public class ParcelController {

    private final ParcelService service;
    private final String localSubject;

    public ParcelController(ParcelService service,
            @Value("${parcel.local-subject:00000000-0000-0000-0000-000000000001}") String localSubject) {
        this.service = service;
        this.localSubject = localSubject;
    }

    private String subject(Jwt jwt) { return jwt == null ? localSubject : jwt.getSubject(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelResponse creer(@AuthenticationPrincipal Jwt jwt,
                                 @Valid @RequestBody CreateParcelRequest req) {
        return ParcelResponse.depuis(service.creer(subject(jwt), req.nom(),
                req.superficieHectares(), req.localisation(), req.latitude(), req.longitude()));
    }

    @GetMapping
    public List<ParcelResponse> lister(@AuthenticationPrincipal Jwt jwt) {
        return service.lister(subject(jwt)).stream().map(ParcelResponse::depuis).toList();
    }

    @GetMapping("/{id}")
    public ParcelResponse consulter(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ParcelResponse.depuis(service.consulter(subject(jwt), id));
    }

    @PutMapping("/{id}")
    public ParcelResponse modifier(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                    @Valid @RequestBody UpdateParcelRequest req) {
        return ParcelResponse.depuis(service.modifier(subject(jwt), id, req.nom(),
                req.superficieHectares(), req.localisation(), req.latitude(), req.longitude(), req.version()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.supprimer(subject(jwt), id);
    }

    @PatchMapping("/{id}/agronomy")
    public ParcelResponse modifierCaracteristiquesAgronomiques(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateParcelAgronomyRequest req) {
        return ParcelResponse.depuis(
            service.modifierCaracteristiquesAgronomiques(subject(jwt), id, req)
        );
    }
}
