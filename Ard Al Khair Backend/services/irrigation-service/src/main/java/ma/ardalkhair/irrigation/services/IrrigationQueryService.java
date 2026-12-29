package ma.ardalkhair.irrigation.services;

import java.util.List;
import java.util.UUID;
import ma.ardalkhair.irrigation.clients.ParcelAuthorizationClient;
import ma.ardalkhair.irrigation.dtos.CalculationStatusResponse;
import ma.ardalkhair.irrigation.dtos.IrrigationDashboardResponse;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class IrrigationQueryService {
    private final IrrigationCalculationJobRepository jobs;
    private final IrrigationRecommendationRepository recommendations;
    private final ParcelAuthorizationClient parcelAuthorization;
    private final IrrigationMapper mapper;

    public IrrigationQueryService(IrrigationCalculationJobRepository jobs,
            IrrigationRecommendationRepository recommendations, ParcelAuthorizationClient parcelAuthorization,
            IrrigationMapper mapper) {
        this.jobs = jobs;
        this.recommendations = recommendations;
        this.parcelAuthorization = parcelAuthorization;
        this.mapper = mapper;
    }

    public CalculationStatusResponse status(UUID taskId, Jwt userToken) {
        IrrigationCalculationJob job = jobs.findByIdAndOwnerSubject(taskId, userToken.getSubject())
                .orElseThrow(() -> new IrrigationNotFoundException("Calcul de l'irrigation introuvable."));
        parcelAuthorization.assertOwned(job.getParcelId(), userToken);
        var result = recommendations.findByCalculationJob_Id(job.getId()).orElse(null);
        return mapper.status(job, result);
    }

    public IrrigationDashboardResponse dashboard(UUID parcelId, Jwt userToken) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        String owner = userToken.getSubject();
        var latest = recommendations.findFirstByOwnerSubjectAndParcelIdOrderByCreatedAtDesc(owner, parcelId)
                .orElse(null);
        List<IrrigationCalculationJob> active = jobs.findByOwnerSubjectAndParcelIdAndStatusInOrderByCreatedAtDesc(
                owner, parcelId, List.of(CalculationStatus.QUEUED, CalculationStatus.PUBLISHED));
        List<CalculationStatusResponse> pending = active.stream().map(job -> mapper.status(job, null)).toList();
        JsonNode result = latest == null ? null : mapper.read(latest.getResponseJson()).path("result");
        String farmId = latest == null ? null : latest.getFarmId();
        String cropId = latest == null ? null : latest.getCropId();
        
        // Déterminer la disponibilité selon le outcome
        String availability;
        if (latest == null) {
            availability = "NO_SCIENTIFIC_RESULT";
        } else if (latest.getOutcome() == ScientificOutcome.ABSTAINED) {
            availability = "SCIENTIFIC_ABSTENTION";
        } else if (latest.getOutcome() == ScientificOutcome.ESTIMATED) {
            availability = "ESTIMATIVE_RESULT_AVAILABLE";
        } else {
            availability = "SCIENTIFIC_RESULT_AVAILABLE";
        }
        
        return new IrrigationDashboardResponse("a07.v1", parcelId, farmId, cropId, result, pending, availability);
    }

    public Page<CalculationStatusResponse> history(UUID parcelId, Jwt userToken, Pageable pageable, CalculationOperation operation) {
        parcelAuthorization.assertOwned(parcelId, userToken);
        Pageable bounded = bounded(pageable);
        var ownedJobs = operation == null
                ? jobs.findByOwnerSubjectAndParcelId(userToken.getSubject(), parcelId, bounded)
                : jobs.findByOwnerSubjectAndParcelIdAndOperation(userToken.getSubject(), parcelId, operation, bounded);
        return ownedJobs.map(job -> mapper.status(job, recommendations.findByCalculationJob_Id(job.getId()).orElse(null)));
    }

    public PageRequest bounded(Pageable pageable) {
        int size = Math.min(pageable.getPageSize(), 100);
        return PageRequest.of(pageable.getPageNumber(), size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
