package ma.ardalkhair.irrigation.services;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.IrrigationExecutionResponse;
import ma.ardalkhair.irrigation.dtos.RecordExecutionRequest;
import ma.ardalkhair.irrigation.entities.IrrigationExecution;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IrrigationExecutionService {
    private final IrrigationExecutionRepository executions;
    private final IrrigationPlanRepository plans;
    private final ParcelAuthorizationClient parcelAuthorization;

    public IrrigationExecutionService(IrrigationExecutionRepository executions, IrrigationPlanRepository plans,
            ParcelAuthorizationClient parcelAuthorization) {
        this.executions = executions;
        this.plans = plans;
        this.parcelAuthorization = parcelAuthorization;
    }

    @Transactional
    public IrrigationExecutionResponse record(UUID parcelId, RecordExecutionRequest request, Jwt userToken) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        if (request.executedAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("La date d'exécution ne peut pas être dans le futur.");
        }
        var plan = request.planId() == null ? null : plans.findByIdAndOwnerSubject(
                request.planId(), userToken.getSubject())
                .orElseThrow(() -> new IrrigationNotFoundException("Plan d'irrigation introuvable."));
        if (plan != null && (!plan.getParcelId().equals(parcelId) || plan.getStatus() != PlanStatus.CONFIRMED)) {
            throw new IrrigationConflictException("Une exécution liée exige un plan confirmé de cette parcelle.");
        }
        IrrigationExecution saved = executions.save(new IrrigationExecution(UUID.randomUUID(),
                userToken.getSubject(), parcelId, plan, request.executedAt(), request.netDoseMm(),
                request.grossDoseMm(), request.volumeM3(), request.durationMinutes(), request.method(),
                request.notes(), Instant.now()));
        return response(saved);
    }

    public Page<IrrigationExecutionResponse> list(UUID parcelId, Jwt userToken, Pageable pageable) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "executedAt"));
        return executions.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId, bounded)
                .map(IrrigationExecutionService::response);
    }

    private static IrrigationExecutionResponse response(IrrigationExecution value) {
        return new IrrigationExecutionResponse(value.getId(), value.getParcelId(),
                value.getPlan() == null ? null : value.getPlan().getId(), value.getExecutedAt(),
                value.getNetDoseMm(), value.getGrossDoseMm(), value.getVolumeM3(), value.getDurationMinutes(),
                value.getMethod(), value.getNotes(), value.getRecordedBy(), value.getCreatedAt());
    }
}
