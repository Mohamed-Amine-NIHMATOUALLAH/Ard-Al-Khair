package ma.ardalkhair.irrigation.restControllers;

import java.util.UUID;
import jakarta.validation.Valid;
import ma.ardalkhair.irrigation.dtos.CreatePlanRequest;
import ma.ardalkhair.irrigation.dtos.CompletePlanRequest;
import ma.ardalkhair.irrigation.dtos.IrrigationExecutionResponse;
import ma.ardalkhair.irrigation.dtos.IrrigationPlanResponse;
import ma.ardalkhair.irrigation.dtos.PlanDecisionRequest;
import ma.ardalkhair.irrigation.dtos.UpdatePlanScheduleRequest;
import ma.ardalkhair.irrigation.services.IrrigationExecutionService;
import ma.ardalkhair.irrigation.services.IrrigationPlanService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/irrigation")
public class IrrigationPlansController {
    private final IrrigationPlanService plans;
    private final IrrigationExecutionService executions;

    public IrrigationPlansController(IrrigationPlanService plans, IrrigationExecutionService executions) {
        this.plans = plans;
        this.executions = executions;
    }

    @PostMapping("/plans")
    public IrrigationPlanResponse create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreatePlanRequest request) {
        return plans.create(request, jwt);
    }

    @GetMapping("/parcels/{parcelId}/plans")
    public Page<IrrigationPlanResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID parcelId,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return plans.list(parcelId, jwt, pageable);
    }

    @PostMapping("/plans/{planId}/confirm")
    public IrrigationPlanResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId) {
        return plans.confirm(planId, jwt);
    }

    @PutMapping("/plans/{planId}")
    public IrrigationPlanResponse updateSchedule(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId,
            @Valid @RequestBody UpdatePlanScheduleRequest request) {
        return plans.updateSchedule(planId, request, jwt);
    }

    @PostMapping("/plans/{planId}/postpone")
    public IrrigationPlanResponse postpone(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId,
            @Valid @RequestBody UpdatePlanScheduleRequest request) {
        return plans.postpone(planId, request, jwt);
    }

    @PostMapping("/plans/{planId}/complete")
    public IrrigationExecutionResponse complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId,
            @Valid @RequestBody CompletePlanRequest request) {
        return executions.completePlan(planId, request, jwt);
    }

    @PostMapping("/plans/{planId}/reject")
    public IrrigationPlanResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId,
            @Valid @RequestBody PlanDecisionRequest request) {
        return plans.reject(planId, request.reason(), jwt);
    }

    @PostMapping("/plans/{planId}/cancel")
    public IrrigationPlanResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID planId,
            @Valid @RequestBody PlanDecisionRequest request) {
        return plans.cancel(planId, request.reason(), jwt);
    }
}
