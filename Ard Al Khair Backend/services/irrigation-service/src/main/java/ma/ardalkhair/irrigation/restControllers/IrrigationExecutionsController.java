package ma.ardalkhair.irrigation.restControllers;

import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.irrigation.dtos.IrrigationExecutionResponse;
import ma.ardalkhair.irrigation.dtos.RecordExecutionRequest;
import ma.ardalkhair.irrigation.services.IrrigationExecutionService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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

@RestController
@RequestMapping("/api/v1/irrigation/parcels/{parcelId}/executions")
public class IrrigationExecutionsController {
    private final IrrigationExecutionService executions;

    public IrrigationExecutionsController(IrrigationExecutionService executions) {
        this.executions = executions;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IrrigationExecutionResponse record(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId,
            @Valid @RequestBody RecordExecutionRequest request) {
        return executions.record(parcelId, request, jwt);
    }

    @GetMapping
    public Page<IrrigationExecutionResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return executions.list(parcelId, jwt, pageable);
    }
}
