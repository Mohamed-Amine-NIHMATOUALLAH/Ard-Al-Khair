package ma.ardalkhair.irrigation.services;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CompletePlanRequest;
import ma.ardalkhair.irrigation.dtos.IrrigationExecutionResponse;
import ma.ardalkhair.irrigation.dtos.RecordExecutionRequest;
import ma.ardalkhair.irrigation.entities.IrrigationExecution;
import ma.ardalkhair.irrigation.entities.IrrigationPlanHistory;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanHistoryRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanRepository;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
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
    private final IrrigationPlanHistoryRepository history;
    private final ParcelAuthorizationClient parcelAuthorization;
    private final IrrigationMapper mapper;

    public IrrigationExecutionService(IrrigationExecutionRepository executions, IrrigationPlanRepository plans,
            IrrigationPlanHistoryRepository history, ParcelAuthorizationClient parcelAuthorization,
            IrrigationMapper mapper) {
        this.executions = executions;
        this.plans = plans;
        this.history = history;
        this.parcelAuthorization = parcelAuthorization;
        this.mapper = mapper;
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
        if (plan != null && (!plan.getParcelId().equals(parcelId)
                || (plan.getStatus() != PlanStatus.CONFIRMED && plan.getStatus() != PlanStatus.POSTPONED))) {
            throw new IrrigationConflictException("Une exécution liée exige un programme confirmé ou reporté de cette parcelle.");
        }
        if (plan != null && executions.existsByPlan_Id(plan.getId())) {
            throw new IrrigationConflictException("Une exécution est déjà enregistrée pour ce programme.");
        }
        IrrigationExecution saved = executions.save(new IrrigationExecution(UUID.randomUUID(),
                userToken.getSubject(), parcelId, plan, request.executedAt(), request.netDoseMm(),
                request.grossDoseMm(), request.volumeM3(), request.durationMinutes(), request.method(),
                request.notes(), Instant.now()));
        if (plan != null) {
            PlanStatus previousStatus = plan.getStatus();
            plan.complete(userToken.getSubject());
            history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), userToken.getSubject(),
                    previousStatus.name(), PlanStatus.COMPLETED.name(), userToken.getSubject(),
                    "Exécution enregistrée", Instant.now()));
        }
        return response(saved);
    }

    @Transactional
    public IrrigationExecutionResponse completePlan(UUID planId, CompletePlanRequest request, Jwt userToken) {
        var plan = plans.findByIdAndOwnerSubject(planId, userToken.getSubject())
                .orElseThrow(() -> new IrrigationNotFoundException("Programme d’irrigation introuvable."));
        parcelAuthorization.assertOwned(plan.getParcelId(), userToken);
        return record(plan.getParcelId(), new RecordExecutionRequest(planId, request.executedAt(),
                request.netDoseMm(), request.grossDoseMm(), request.volumeM3(), request.durationMinutes(),
                request.method(), request.notes()), userToken);
    }

    @Transactional(readOnly = true)
    public Page<IrrigationExecutionResponse> list(UUID parcelId, Jwt userToken, Pageable pageable) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "executedAt"));
        return executions.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId, bounded)
                .map(this::response);
    }

    private IrrigationExecutionResponse response(IrrigationExecution value) {
        var plan = value.getPlan();
        return new IrrigationExecutionResponse(value.getId(), value.getParcelId(),
                plan == null ? null : plan.getId(), value.getExecutedAt(),
                value.getNetDoseMm(), value.getGrossDoseMm(), value.getVolumeM3(), value.getDurationMinutes(),
                value.getMethod(), value.getNotes(), value.getRecordedBy(), value.getCreatedAt(),
                plan == null ? null : plan.getStatus(),
                plan == null ? null : plan.getScheduledStart(), plannedVolume(plan));
    }

    private java.math.BigDecimal plannedVolume(ma.ardalkhair.irrigation.entities.IrrigationPlan plan) {
        if (plan == null) return null;
        var proposal = mapper.read(plan.getProposalJson());
        var volume = proposal.path("water_volume_m3");
        if (volume.isNumber()) return volume.decimalValue();
        volume = proposal.path("total_water_volume_m3");
        if (volume.isNumber()) return volume.decimalValue();
        volume = proposal.path("recommended_volume_liters");
        return volume.isNumber() ? volume.decimalValue().movePointLeft(3) : null;
    }
}
