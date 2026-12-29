package ma.ardalkhair.irrigation.restControllers;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.HttpParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CalculationAcceptedResponse;
import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.services.CalculationSubmissionService;
import ma.ardalkhair.irrigation.services.IrrigationDataAssemblyService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/** Builds the scientific request from persisted parcel data, without a user-supplied JSON file. */
@RestController
@RequestMapping("/api/v1/irrigation/parcels/{parcelId}")
public class IrrigationAutomaticController {
    private final HttpParcelAuthorizationClient parcels;
    private final CalculationSubmissionService submissions;
    private final ObjectMapper mapper;
    private final IrrigationDataAssemblyService assembly;

    public IrrigationAutomaticController(HttpParcelAuthorizationClient parcels,
            CalculationSubmissionService submissions, ObjectMapper mapper,
            IrrigationDataAssemblyService assembly) {
        this.parcels = parcels;
        this.submissions = submissions;
        this.mapper = mapper;
        this.assembly = assembly;
    }

    public record AutomaticRequest(CalculationOperation operation) { }

    @PostMapping("/calculations/automatic")
    public ResponseEntity<CalculationAcceptedResponse> calculate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID parcelId, @RequestBody AutomaticRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        if (request == null || (request.operation() != CalculationOperation.RECOMMENDATION
                && request.operation() != CalculationOperation.FORECAST
                && request.operation() != CalculationOperation.WATER_NEEDS)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Opération non prise en charge.");
        }
        var parcel = parcels.getOwned(parcelId, jwt);
        double area = parcel.path("superficieHectares").asDouble(0);
        if (!Double.isFinite(area) || area <= 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La superficie de la parcelle doit être renseignée.");
        }
        if (!parcel.path("latitude").isNumber() || !parcel.path("longitude").isNumber()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Les coordonnées de la parcelle doivent être renseignées.");
        }
        var assembled = assembly.assemble(
                parcelId, jwt, request.operation() != CalculationOperation.FORECAST);
        Map<String, Object> calculation = assembled.calculationRequest();
        Map<String, Object> scientificInput = new LinkedHashMap<>();
        scientificInput.put("calculation_request", calculation);
        scientificInput.put("irrigation_history_verified", true);
        if (assembled.fieldRootzoneMeasurement() != null) {
            scientificInput.put("field_rootzone_measurement", assembled.fieldRootzoneMeasurement());
        }
        if (assembled.regionalHistoryContract() != null) {
            scientificInput.put("regional_history_contract", assembled.regionalHistoryContract());
        }
        var payload = mapper.valueToTree(scientificInput);
        @SuppressWarnings("unchecked")
        Map<String, Object> context = (Map<String, Object>) calculation.get("context");
        String cropId = String.valueOf(context.getOrDefault("crop_id", "unassigned"));
        var submission = new CreateCalculationRequest(request.operation(), parcelId, "unassigned",
                cropId, payload, null);
        var accepted = submissions.submit(submission, jwt, idempotencyKey, null);
        return ResponseEntity.status(HttpStatus.ACCEPTED).location(URI.create(accepted.statusUrl())).body(accepted);
    }
}
