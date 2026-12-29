package ma.ardalkhair.irrigation.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.temporal.ChronoUnit;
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

    @Test
    void confirmedPlanCanBeRescheduledAndPostponedThenCompleted() {
        Instant initialStart = Instant.now().plus(3600, ChronoUnit.SECONDS);
        IrrigationPlan plan = new IrrigationPlan(UUID.randomUUID(), recommendation(), "{}", null,
                initialStart, initialStart.plusSeconds(1800), "test", Instant.now());
        plan.confirm("owner", Instant.now());
        Instant updatedStart = initialStart.plusSeconds(7200);

        plan.reschedule(updatedStart, updatedStart.plusSeconds(1800));
        plan.postpone(updatedStart.plusSeconds(3600), updatedStart.plusSeconds(5400), "owner", "Météo");
        plan.complete("owner");

        assertEquals(PlanStatus.COMPLETED, plan.getStatus());
        assertEquals(updatedStart.plusSeconds(3600), plan.getScheduledStart());
        assertEquals("owner", plan.getDecidedBy());
    }

    @Test
    void proposedPlanCannotBeCompleted() {
        IrrigationPlan plan = plan(recommendation());

        assertThrows(IllegalStateException.class, () -> plan.complete("owner"));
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
