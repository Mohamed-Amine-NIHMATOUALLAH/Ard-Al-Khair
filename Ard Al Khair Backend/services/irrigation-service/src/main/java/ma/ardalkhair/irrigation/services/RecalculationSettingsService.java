package ma.ardalkhair.irrigation.services;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.RecalculationSettingsRequest;
import ma.ardalkhair.irrigation.dtos.RecalculationSettingsResponse;
import ma.ardalkhair.irrigation.dtos.RecalculationHistoryResponse;
import ma.ardalkhair.irrigation.entities.RecalculationSettings;
import ma.ardalkhair.irrigation.repositories.RecalculationSettingsRepository;
import ma.ardalkhair.irrigation.repositories.RecalculationHistoryRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecalculationSettingsService {
    private final RecalculationSettingsRepository settings;
    private final RecalculationHistoryRepository history;
    private final ParcelAuthorizationClient parcelAuthorization;

    public RecalculationSettingsService(RecalculationSettingsRepository settings,
            RecalculationHistoryRepository history, ParcelAuthorizationClient parcelAuthorization) {
        this.settings = settings;
        this.history = history;
        this.parcelAuthorization = parcelAuthorization;
    }

    public RecalculationSettingsResponse get(UUID parcelId, Jwt userToken) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        return settings.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId)
                .map(RecalculationSettingsService::response)
                .orElseGet(() -> new RecalculationSettingsResponse(parcelId, false, 24, null,
                        "DISABLED", 0));
    }

    @Transactional
    public RecalculationSettingsResponse update(UUID parcelId, RecalculationSettingsRequest request,
            Jwt userToken) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        if (request.intervalHours() != 6 && request.intervalHours() != 12 && request.intervalHours() != 24) {
            throw new IllegalArgumentException("La fréquence doit être de 6, 12 ou 24 heures.");
        }
        Instant now = Instant.now();
        RecalculationSettings value = settings.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId)
                .orElseGet(() -> new RecalculationSettings(UUID.randomUUID(), userToken.getSubject(),
                        parcelId, false, request.intervalHours(), now, null));
        value.configure(request.enabled(), request.intervalHours(), now,
                request.enabled() ? now.plusSeconds(request.intervalHours() * 3600L) : null);
        return response(settings.save(value));
    }

    public Page<RecalculationHistoryResponse> history(UUID parcelId, Jwt userToken, Pageable pageable) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return history.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId, bounded)
                .map(item -> new RecalculationHistoryResponse(item.getId(), item.getParcelId(),
                        item.getPreviousRecommendationId(), item.getCalculationJobId(),
                        item.getStatus(), item.getReason(), item.getCreatedAt()));
    }

    private static RecalculationSettingsResponse response(RecalculationSettings value) {
        String state = !value.isEnabled() ? "DISABLED" : "WAITING_FOR_VERIFIED_INPUTS";
        return new RecalculationSettingsResponse(value.getParcelId(), value.isEnabled(),
                value.getIntervalHours(), value.getNextDueAt(), state, value.getVersion());
    }
}
