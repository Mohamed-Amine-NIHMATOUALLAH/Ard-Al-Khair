package ma.ardalkhair.irrigation.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlanDecisionRequest(@NotBlank @Size(max = 500) String reason) { }
