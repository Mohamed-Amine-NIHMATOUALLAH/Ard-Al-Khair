package ma.ardalkhair.irrigation.restControllers;

import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.irrigation.dtos.RecalculationHistoryResponse;
import ma.ardalkhair.irrigation.dtos.RecalculationSettingsRequest;
import ma.ardalkhair.irrigation.dtos.RecalculationSettingsResponse;
import ma.ardalkhair.irrigation.services.RecalculationSettingsService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/irrigation/parcels/{parcelId}/recalculation")
public class RecalculationSettingsController {
    private final RecalculationSettingsService settings;

    public RecalculationSettingsController(RecalculationSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping("/settings")
    public RecalculationSettingsResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId) {
        return settings.get(parcelId, jwt);
    }

    @PutMapping("/settings")
    public RecalculationSettingsResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId,
            @Valid @RequestBody RecalculationSettingsRequest request) {
        return settings.update(parcelId, request, jwt);
    }

    @GetMapping("/history")
    public Page<RecalculationHistoryResponse> history(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID parcelId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return settings.history(parcelId, jwt, pageable);
    }
}
