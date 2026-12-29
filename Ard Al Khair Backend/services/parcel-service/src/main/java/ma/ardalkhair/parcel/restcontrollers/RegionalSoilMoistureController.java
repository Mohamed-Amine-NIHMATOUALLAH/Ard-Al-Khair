package ma.ardalkhair.parcel.restcontrollers;

import ma.ardalkhair.parcel.services.RegionalSoilMoistureService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/regional-soil-moisture")
public class RegionalSoilMoistureController {
    private final RegionalSoilMoistureService service;

    public RegionalSoilMoistureController(RegionalSoilMoistureService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public Map<String, Object> status(@AuthenticationPrincipal Jwt jwt,
                                      @RequestParam("parcelId") UUID parcelId,
                                      @RequestParam(value = "calculationAt", required = false) Instant calculationAt) {
        String subject = jwt == null ? null : jwt.getSubject();
        if (subject == null) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNAUTHORIZED);
        return service.status(subject, parcelId, calculationAt == null ? Instant.now() : calculationAt);
    }
}
