package ma.ardalkhair.irrigation.services;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CreatePlanRequest;
import ma.ardalkhair.irrigation.dtos.UpdatePlanScheduleRequest;
import ma.ardalkhair.irrigation.dtos.IrrigationPlanResponse;
import ma.ardalkhair.irrigation.entities.IrrigationPlan;
import ma.ardalkhair.irrigation.entities.IrrigationPlanHistory;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import ma.ardalkhair.irrigation.exceptions.IrrigationConflictException;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanHistoryRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

@Service
public class IrrigationPlanService {
    private final IrrigationCalculationJobRepository jobs;
    private final IrrigationRecommendationRepository recommendations;
    private final IrrigationPlanRepository plans;
    private final IrrigationPlanHistoryRepository history;
    private final IrrigationExecutionRepository executions;
    private final ParcelAuthorizationClient parcelAuthorization;
    private final IrrigationMapper mapper;

    public IrrigationPlanService(IrrigationCalculationJobRepository jobs,
            IrrigationRecommendationRepository recommendations, IrrigationPlanRepository plans,
            IrrigationPlanHistoryRepository history, IrrigationExecutionRepository executions,
            ParcelAuthorizationClient parcelAuthorization, IrrigationMapper mapper) {
        this.jobs = jobs;
        this.recommendations = recommendations;
        this.plans = plans;
        this.history = history;
        this.executions = executions;
        this.parcelAuthorization = parcelAuthorization;
        this.mapper = mapper;
    }

    @Transactional
    public IrrigationPlanResponse create(CreatePlanRequest request, Jwt userToken) {
        String owner = userToken.getSubject();
        var job = jobs.findByIdAndOwnerSubject(request.calculationJobId(), owner)
                .orElseThrow(() -> new IrrigationNotFoundException("Calcul de l'irrigation introuvable."));
        parcelAuthorization.assertOwned(job.getParcelId(), userToken);
        if (job.getStatus() != CalculationStatus.COMPLETED
                || job.getScientificOutcome() == null
                || job.getScientificOutcome().name().equals("ABSTAINED")) {
            throw new IrrigationConflictException("Une abstention ou un calcul incomplet ne peut pas créer un plan.");
        }
        var recommendation = recommendations.findByCalculationJob_Id(job.getId())
                .orElseThrow(() -> new IrrigationNotFoundException("Résultat scientifique introuvable."));
        JsonNode envelope = mapper.read(recommendation.getResponseJson());
        JsonNode proposal = envelope.path("result").path("planning_proposal");
        if (!proposal.isObject() || !proposal.path("human_confirmation_required").asBoolean()) {
            throw new IrrigationConflictException("Aucune proposition exigeant une confirmation humaine n'est disponible.");
        }
        validateSlot(request.scheduledStart(), request.scheduledEnd());
        if (request.revisesPlanId() != null) {
            var previous = plans.findByIdAndOwnerSubject(request.revisesPlanId(), owner)
                    .orElseThrow(() -> new IrrigationNotFoundException("Plan à réviser introuvable."));
            if (!previous.getParcelId().equals(job.getParcelId())
                    || previous.getStatus() != PlanStatus.CONFIRMED) {
                throw new IrrigationConflictException("Seul un plan confirmé de cette parcelle peut être révisé.");
            }
        }
        Instant now = Instant.now();
        IrrigationPlan plan = plans.save(new IrrigationPlan(UUID.randomUUID(), recommendation,
                proposal.toString(), request.revisesPlanId(), request.scheduledStart(),
                request.scheduledEnd(), request.reason(), now));
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), owner, null,
                PlanStatus.PROPOSED.name(), owner, request.reason(), now));
        return response(plan);
    }

    @Transactional
    public IrrigationPlanResponse confirm(UUID planId, Jwt userToken) {
        IrrigationPlan plan = ownedPlan(planId, userToken);
        String owner = userToken.getSubject();
        Instant now = Instant.now();
        if (plan.getRevisesPlanId() != null) {
            IrrigationPlan previous = plans.findByIdAndOwnerSubject(plan.getRevisesPlanId(), owner)
                    .orElseThrow(() -> new IrrigationNotFoundException("Plan antérieur introuvable."));
            if (previous.getStatus() != PlanStatus.CONFIRMED || executions.existsByPlan_Id(previous.getId())) {
                throw new IrrigationConflictException(
                        "Un plan révisé ne peut remplacer qu'un plan confirmé sans exécution enregistrée.");
            }
            previous.supersede();
            history.save(new IrrigationPlanHistory(UUID.randomUUID(), previous.getId(), owner,
                    PlanStatus.CONFIRMED.name(), PlanStatus.SUPERSEDED.name(), owner,
                    "Remplacé après confirmation de la révision " + plan.getId(), now));
        }
        plan.confirm(owner, now);
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), owner,
                PlanStatus.PROPOSED.name(), PlanStatus.CONFIRMED.name(), owner, null, now));
        return response(plan);
    }

    @Transactional
    public IrrigationPlanResponse updateSchedule(UUID planId, UpdatePlanScheduleRequest request, Jwt userToken) {
        IrrigationPlan plan = ownedPlan(planId, userToken);
        ensureNoExecution(plan);
        validateRequiredSlot(request.scheduledStart(), request.scheduledEnd());
        PlanStatus current = plan.getStatus();
        plan.reschedule(request.scheduledStart(), request.scheduledEnd());
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), userToken.getSubject(),
                current.name(), current.name(), userToken.getSubject(), request.reason(), Instant.now()));
        return response(plan);
    }

    @Transactional
    public IrrigationPlanResponse postpone(UUID planId, UpdatePlanScheduleRequest request, Jwt userToken) {
        IrrigationPlan plan = ownedPlan(planId, userToken);
        ensureNoExecution(plan);
        validateRequiredSlot(request.scheduledStart(), request.scheduledEnd());
        PlanStatus previous = plan.getStatus();
        plan.postpone(request.scheduledStart(), request.scheduledEnd(), userToken.getSubject(), request.reason());
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), userToken.getSubject(),
                previous.name(), PlanStatus.POSTPONED.name(), userToken.getSubject(), request.reason(), Instant.now()));
        return response(plan);
    }

    @Transactional
    public IrrigationPlanResponse reject(UUID planId, String reason, Jwt userToken) {
        IrrigationPlan plan = ownedPlan(planId, userToken);
        String owner = userToken.getSubject();
        plan.reject(owner, reason);
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), owner,
                PlanStatus.PROPOSED.name(), PlanStatus.REJECTED.name(), owner, reason, Instant.now()));
        return response(plan);
    }

    @Transactional
    public IrrigationPlanResponse cancel(UUID planId, String reason, Jwt userToken) {
        IrrigationPlan plan = ownedPlan(planId, userToken);
        ensureNoExecution(plan);
        PlanStatus previousStatus = plan.getStatus();
        plan.cancel(userToken.getSubject(), reason);
        history.save(new IrrigationPlanHistory(UUID.randomUUID(), plan.getId(), userToken.getSubject(),
                previousStatus.name(), PlanStatus.CANCELLED.name(), userToken.getSubject(),
                reason, Instant.now()));
        return response(plan);
    }

    @Transactional(readOnly = true)
    public Page<IrrigationPlanResponse> list(UUID parcelId, Jwt userToken, Pageable pageable) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return plans.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId, bounded).map(this::response);
    }

    private IrrigationPlan ownedPlan(UUID planId, Jwt userToken) {
        IrrigationPlan plan = plans.findByIdAndOwnerSubject(planId, userToken.getSubject())
                .orElseThrow(() -> new IrrigationNotFoundException("Plan d'irrigation introuvable."));
        parcelAuthorization.assertOwned(plan.getParcelId(), userToken);
        return plan;
    }

    private void ensureNoExecution(IrrigationPlan plan) {
        if (executions.existsByPlan_Id(plan.getId())) {
            throw new IrrigationConflictException("Un programme avec une exécution enregistrée ne peut plus être modifié.");
        }
    }

    private IrrigationPlanResponse response(IrrigationPlan plan) {
        return new IrrigationPlanResponse(plan.getId(), plan.getParcelId(), plan.getRecommendation().getId(),
                plan.getRevisesPlanId(), plan.getStatus(), mapper.read(plan.getProposalJson()),
                plan.getScheduledStart(), plan.getScheduledEnd(), plan.getCreationReason(), plan.getCreatedAt(),
                plan.getConfirmedAt(), plan.getDecidedBy(), plan.getDecisionReason(), plan.getVersion());
    }

    private static void validateSlot(Instant start, Instant end) {
        if ((start == null) != (end == null) || (start != null && !end.isAfter(start))) {
            throw new IllegalArgumentException("Un créneau complet avec une fin postérieure au début est requis.");
        }
    }

    private static void validateRequiredSlot(Instant start, Instant end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException("Un créneau complet avec une fin postérieure au début est requis.");
        }
    }
}
