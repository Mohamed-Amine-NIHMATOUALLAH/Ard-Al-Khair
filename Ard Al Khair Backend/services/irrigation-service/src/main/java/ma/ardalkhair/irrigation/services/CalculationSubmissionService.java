package ma.ardalkhair.irrigation.services;

import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CalculationAcceptedResponse;
import ma.ardalkhair.irrigation.dtos.CreateCalculationRequest;
import ma.ardalkhair.irrigation.validation.A07PayloadValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class CalculationSubmissionService {
    private final ParcelAuthorizationClient parcelAuthorization;
    private final A07PayloadValidator validator;
    private final CalculationJobWriter writer;

    public CalculationSubmissionService(ParcelAuthorizationClient parcelAuthorization,
            A07PayloadValidator validator, CalculationJobWriter writer) {
        this.parcelAuthorization = parcelAuthorization;
        this.validator = validator;
        this.writer = writer;
    }

    public CalculationAcceptedResponse submit(CreateCalculationRequest request, Jwt userToken,
            String idempotencyKey, String correlationId) {
        validator.validate(request);
        parcelAuthorization.assertOwned(request.parcelId(), userToken);
        UUID taskId = idempotencyKey == null || idempotencyKey.isBlank()
                ? UUID.randomUUID()
                : parseIdempotencyKey(idempotencyKey);
        String effectiveCorrelationId = correlationId == null || correlationId.isBlank()
                ? UUID.randomUUID().toString()
                : correlationId;
        if (effectiveCorrelationId.length() > 128) {
            throw new IllegalArgumentException("Correlation-Id exceeds 128 characters.");
        }
        return writer.create(request, userToken.getSubject(), taskId, effectiveCorrelationId);
    }

    private static UUID parseIdempotencyKey(String key) {
        try {
            return UUID.fromString(key);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Idempotency-Key must be a UUID.", exception);
        }
    }
}
