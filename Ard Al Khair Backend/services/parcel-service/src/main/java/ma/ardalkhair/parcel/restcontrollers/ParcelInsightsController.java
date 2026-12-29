package ma.ardalkhair.parcel.restcontrollers;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import ma.ardalkhair.parcel.services.ParcelInsightsService;
import ma.ardalkhair.parcel.services.ParcelInsightsService.CropEvaluation;
import ma.ardalkhair.parcel.services.ParcelInsightsService.CropRecord;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/parcels/{id}")
public class ParcelInsightsController {
    private final ParcelInsightsService insights;

    public ParcelInsightsController(ParcelInsightsService insights) {
        this.insights = insights;
    }

    @PostMapping("/crop-recommendations")
    @ResponseStatus(HttpStatus.CREATED)
    public CropRecord recommend(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestBody CropEvaluation evaluation) {
        return insights.evaluate(subject(jwt), id, evaluation);
    }

    @GetMapping("/crop-recommendations")
    public List<CropRecord> recommendations(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return insights.recommendations(subject(jwt), id);
    }

    @GetMapping("/weather")
    public Map<String, Object> weather(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return insights.weather(subject(jwt), id);
    }

    private static String subject(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return jwt.getSubject();
    }
}
