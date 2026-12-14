package ma.ardalkhair.irrigation.restControllers;

import java.net.URI;
import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.irrigation.dtos.CalculationAcceptedResponse;
import ma.ardalkhair.irrigation.dtos.CalculationStatusResponse;
import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.dtos.IrrigationDashboardResponse;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.services.CalculationSubmissionService;
import ma.ardalkhair.irrigation.services.IrrigationQueryService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/irrigation")
public class IrrigationCalculationsController {
    private final CalculationSubmissionService submissions;
    private final IrrigationQueryService queries;

    public IrrigationCalculationsController(CalculationSubmissionService submissions,
            IrrigationQueryService queries) {
        this.submissions = submissions;
        this.queries = queries;
    }

    @PostMapping("/calculations")
    public ResponseEntity<CalculationAcceptedResponse> submit(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody CreateCalculationRequest request) {
        CalculationAcceptedResponse response = submissions.submit(request, jwt, idempotencyKey, correlationId);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .location(URI.create(response.statusUrl()))
                .header("X-Correlation-ID", response.correlationId())
                .body(response);
    }

    @GetMapping("/calculations/{taskId}")
    public CalculationStatusResponse status(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID taskId) {
        return queries.status(taskId, jwt);
    }

    @GetMapping("/parcels/{parcelId}/dashboard")
    public IrrigationDashboardResponse dashboard(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId) {
        return queries.dashboard(parcelId, jwt);
    }

    @GetMapping("/parcels/{parcelId}/recommendations")
    public Page<CalculationStatusResponse> recommendations(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID parcelId,
            @RequestParam(required = false) CalculationOperation operation,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return queries.history(parcelId, jwt, pageable, operation);
    }
}
