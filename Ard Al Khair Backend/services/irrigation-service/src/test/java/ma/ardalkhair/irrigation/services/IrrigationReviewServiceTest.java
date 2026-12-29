package ma.ardalkhair.irrigation.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

class IrrigationReviewServiceTest {
    private final IrrigationCalculationJobRepository jobs = mock(IrrigationCalculationJobRepository.class);
    private final IrrigationReviewService service = new IrrigationReviewService(jobs,
            mock(IrrigationRecommendationRepository.class), mock(IrrigationMapper.class));
    private final UUID id = UUID.randomUUID();

    private IrrigationCalculationJob job(ScientificOutcome outcome) {
        Instant now = Instant.now();
        var job = new IrrigationCalculationJob(id, "farmer", UUID.randomUUID(), "farm", "crop",
                CalculationOperation.RECOMMENDATION, "correlation", "{}", now, now.plusSeconds(600));
        job.complete("result", outcome, now);
        job.referTo("advisor@example.test");
        when(jobs.lockById(id)).thenReturn(Optional.of(job));
        return job;
    }

    private Jwt advisor(String subject, String email) {
        return Jwt.withTokenValue("test").header("alg", "RS256").subject(subject)
                .claim("realm_access", Map.of("roles", List.of("CONSEILLER_AGRICOLE")))
                .claim("email_verified", true).claim("email", email).build();
    }

    @Test
    void scientificAbstentionCannotBeConfirmed() {
        var job = job(ScientificOutcome.ABSTAINED);
        var error = assertThrows(ResponseStatusException.class,
                () -> service.decide(advisor("advisor", "advisor@example.test"), id, true, "Avis"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertNull(job.getHumanDecision());
    }

    @Test
    void unrelatedAdvisorCannotDecideAndDecisionCannotBeRepeated() {
        var job = job(ScientificOutcome.COMPLETED);
        assertThrows(RuntimeException.class,
                () -> service.decide(advisor("other", "other@example.test"), id, true, "Avis"));
        service.decide(advisor("advisor", "advisor@example.test"), id, false, "Risque non résolu");
        assertEquals("REJECTED", job.getHumanDecision());
        assertEquals("Risque non résolu", job.getHumanNote());
        var error = assertThrows(ResponseStatusException.class,
                () -> service.decide(advisor("advisor", "advisor@example.test"), id, true, "Nouvel avis"));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }
}
