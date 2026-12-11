package ma.ardalkhair.irrigation.schedulers;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.entities.RecalculationHistory;
import ma.ardalkhair.irrigation.enums.RecalculationAttemptStatus;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import ma.ardalkhair.irrigation.repositories.RecalculationHistoryRepository;
import ma.ardalkhair.irrigation.repositories.RecalculationSettingsRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "ard.irrigation.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class RecalculationScheduler {
    private static final String SKIP_REASON =
            "Aucune source météo/agronomique vérifiée disponible pour recalculer sans inventer des données.";
    private final RecalculationSettingsRepository settings;
    private final RecalculationHistoryRepository history;
    private final IrrigationRecommendationRepository recommendations;

    public RecalculationScheduler(RecalculationSettingsRepository settings,
            RecalculationHistoryRepository history, IrrigationRecommendationRepository recommendations) {
        this.settings = settings;
        this.history = history;
        this.recommendations = recommendations;
    }

    @Scheduled(fixedDelayString = "${ard.irrigation.scheduler.poll-delay:PT30S}")
    @Transactional
    public void processDueSettings() {
        Instant now = Instant.now();
        settings.findTop100ByEnabledTrueAndNextDueAtBeforeOrderByNextDueAtAsc(now).forEach(setting -> {
            UUID previous = recommendations
                    .findFirstByOwnerSubjectAndParcelIdOrderByCreatedAtDesc(
                            setting.getOwnerSubject(), setting.getParcelId())
                    .map(value -> value.getId())
                    .orElse(null);
            history.save(new RecalculationHistory(UUID.randomUUID(), setting.getOwnerSubject(),
                    setting.getParcelId(), previous, null, RecalculationAttemptStatus.SKIPPED_NO_VERIFIED_INPUT,
                    SKIP_REASON, now));
            setting.advance(now.plusSeconds(setting.getIntervalHours() * 3600L));
        });
    }
}
