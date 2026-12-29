package ma.ardalkhair.irrigation.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CompletePlanRequest;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.IrrigationPlan;
import ma.ardalkhair.irrigation.entities.IrrigationRecommendation;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanHistoryRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationPlanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.JsonNode;

class IrrigationExecutionServiceTest {
    private final IrrigationExecutionRepository executions = mock(IrrigationExecutionRepository.class);
    private final IrrigationPlanRepository plans = mock(IrrigationPlanRepository.class);
    private final IrrigationPlanHistoryRepository history = mock(IrrigationPlanHistoryRepository.class);
    private final ParcelAuthorizationClient authorization = mock(ParcelAuthorizationClient.class);
    private final IrrigationMapper mapper = mock(IrrigationMapper.class);
    private final IrrigationExecutionService service =
            new IrrigationExecutionService(executions, plans, history, authorization, mapper);

    @Test
    void completingPlanPersistsExecutionAndClosesPlan() {
        String owner = "owner-subject";
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn(owner);
        IrrigationPlan plan = confirmedPlan(owner);
        when(plans.findByIdAndOwnerSubject(plan.getId(), owner)).thenReturn(Optional.of(plan));
        when(executions.existsByPlan_Id(plan.getId())).thenReturn(false);
        when(executions.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        JsonNode json = mock(JsonNode.class);
        when(mapper.read(anyString())).thenReturn(json);
        when(json.path(anyString())).thenReturn(json);
        when(json.isNumber()).thenReturn(false);

        BigDecimal actualVolume = new BigDecimal("19.4");
        var response = service.completePlan(plan.getId(),
                new CompletePlanRequest(Instant.now().minusSeconds(10), actualVolume,
                        null, null, null, null, "Saisie exploitant"), jwt);

        assertEquals(PlanStatus.COMPLETED, plan.getStatus());
        assertEquals(plan.getId(), response.planId());
        assertEquals(PlanStatus.COMPLETED, response.planStatus());
        assertEquals(actualVolume, response.volumeM3());
        verify(executions).save(any());
        verify(history).save(any());
    }

    @Test
    void completionRejectsSecondExecutionForSamePlan() {
        String owner = "owner-subject";
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn(owner);
        IrrigationPlan plan = confirmedPlan(owner);
        when(plans.findByIdAndOwnerSubject(plan.getId(), owner)).thenReturn(Optional.of(plan));
        when(executions.existsByPlan_Id(plan.getId())).thenReturn(true);

        org.junit.jupiter.api.Assertions.assertThrows(
                ma.ardalkhair.irrigation.exceptions.IrrigationConflictException.class,
                () -> service.completePlan(plan.getId(),
                        new CompletePlanRequest(Instant.now().minusSeconds(1), BigDecimal.ONE,
                                null, null, null, null, null), jwt));

        assertEquals(PlanStatus.CONFIRMED, plan.getStatus());
        verify(executions, times(0)).save(any());
    }

    private static IrrigationPlan confirmedPlan(String owner) {
        Instant start = Instant.now().plusSeconds(3600);
        var job = new IrrigationCalculationJob(UUID.randomUUID(), owner, UUID.randomUUID(),
                "farm-id", "crop-id", CalculationOperation.RECOMMENDATION,
                "correlation-id", "{}", Instant.now(), Instant.now().plusSeconds(600));
        var recommendation = new IrrigationRecommendation(UUID.randomUUID(), job, "{}", Instant.now());
        var plan = new IrrigationPlan(UUID.randomUUID(), recommendation, "{}", null,
                start, start.plusSeconds(1800), "test", Instant.now());
        plan.confirm(owner, Instant.now());
        return plan;
    }
}
