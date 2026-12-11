package ma.ardalkhair.irrigation.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.enums.PlanStatus;
import org.junit.jupiter.api.Test;

class IrrigationPlanTest {
    @Test
    void confirmedPlanCanBeCancelledBeforeExecution() {
        IrrigationRecommendation recommendation = recommendation();
        IrrigationPlan plan = plan(recommendation);
        plan.confirm("owner", Instant.now());

        plan.cancel("owner", "Human request cancelled");

        assertEquals(PlanStatus.CANCELLED, plan.getStatus());
        assertEquals("Human request cancelled", plan.getDecisionReason());
    }

    @Test
    void cancelledPlanCannotBeCancelledTwice() {
        IrrigationPlan plan = plan(recommendation());
        plan.cancel("owner", "No longer needed");

        assertThrows(IllegalStateException.class,
                () -> plan.cancel("owner", "Duplicate cancellation"));
    }

    private static IrrigationRecommendation recommendation() {
        IrrigationCalculationJob job = new IrrigationCalculationJob(
                UUID.randomUUID(), "owner", UUID.randomUUID(), "farm", "crop",
                ma.ardalkhair.irrigation.enums.CalculationOperation.RECOMMENDATION,
                "correlation", "{}", Instant.now(), Instant.now().plusSeconds(600));
        return new IrrigationRecommendation(UUID.randomUUID(), job, "{}", Instant.now());
    }

    private static IrrigationPlan plan(IrrigationRecommendation recommendation) {
        return new IrrigationPlan(UUID.randomUUID(), recommendation, "{\"human_confirmation_required\":true}",
                null, Instant.now(), Instant.now().plusSeconds(3600), "test", Instant.now());
    }
}
