package ma.ardalkhair.irrigation.services;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import ma.ardalkhair.irrigation.dtos.CalculationStatusResponse;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.enums.ScientificOutcome;
import ma.ardalkhair.irrigation.exceptions.IrrigationNotFoundException;
import ma.ardalkhair.irrigation.mappers.IrrigationMapper;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class IrrigationReviewService {
    private final IrrigationCalculationJobRepository jobs;
    private final IrrigationRecommendationRepository recommendations;
    private final IrrigationMapper mapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public IrrigationReviewService(IrrigationCalculationJobRepository jobs,
            IrrigationRecommendationRepository recommendations, IrrigationMapper mapper) {
        this(jobs, recommendations, mapper, null, new ObjectMapper());
    }

    @Autowired
    public IrrigationReviewService(IrrigationCalculationJobRepository jobs,
            IrrigationRecommendationRepository recommendations, IrrigationMapper mapper,
            RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.jobs = jobs;
        this.recommendations = recommendations;
        this.mapper = mapper;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    private static final String SHARED_ADVISOR_QUEUE = "conseiller.demo@ardalkhair.local";

    @Transactional(readOnly = true)
    public Page<CalculationStatusResponse> assigned(Jwt jwt, Pageable pageable) {
        String email = advisorEmail(jwt);
        Pageable bounded = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return jobs.findByReviewEmailIn(List.of(email, SHARED_ADVISOR_QUEUE), bounded).map(this::response);
    }

    @Transactional
    public CalculationStatusResponse refer(Jwt jwt, UUID id, String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adresse du conseiller obligatoire.");
        }
        var job = jobs.lockById(id).filter(row -> jwt.getSubject().equals(row.getOwnerSubject()))
                .orElseThrow(IrrigationReviewService::missing);
        if (job.getStatus() != CalculationStatus.COMPLETED || job.getHumanDecision() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce calcul ne peut plus être transmis.");
        }
        job.referTo(email.trim().toLowerCase(Locale.ROOT));
        return response(job);
    }

    @Transactional
    public CalculationStatusResponse decide(Jwt jwt, UUID id, boolean confirmed, String note) {
        String email = advisorEmail(jwt);
        if (note == null || note.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Une explication est obligatoire.");
        }
        var job = jobs.lockById(id).filter(row -> (email.equals(row.getReviewEmail())
                || SHARED_ADVISOR_QUEUE.equals(row.getReviewEmail()))
                && !jwt.getSubject().equals(row.getOwnerSubject()))
                .orElseThrow(IrrigationReviewService::missing);
        if (job.getHumanDecision() != null || job.getStatus() != CalculationStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La décision est déjà prise ou le calcul est inachevé.");
        }
        job.review(jwt.getSubject(), confirmed, note.trim(), Instant.now());
        notifyFarmer(job, confirmed, note.trim());
        return response(job);
    }

    private void notifyFarmer(IrrigationCalculationJob job, boolean confirmed, String note) {
        if (rabbitTemplate == null) return;
        try {
            String key = (confirmed ? "IRRIGATION_CONFIRMED:" : "IRRIGATION_REJECTED:") + job.getId();
            UUID eventId = UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("version", "1");
            payload.put("cleIdempotence", key);
            payload.put("sourceEvenementId", eventId.toString());
            payload.put("serviceProducteur", "irrigation-service");
            payload.put("typeEvenement", confirmed ? "IRRIGATION_CONFIRMED" : "IRRIGATION_REJECTED");
            payload.put("typeNotification", "IRRIGATION");
            payload.put("priorite", confirmed ? "INFO" : "AVERTISSEMENT");
            payload.put("titreKey", confirmed ? "Décision d’irrigation validée par le conseiller"
                    : "Décision d’irrigation rejetée par le conseiller");
            payload.put("messageKey", confirmed ? "irrigation.confirmed" : "irrigation.rejected");
            payload.put("referenceObjet", job.getId().toString());
            payload.put("correlationId", job.getId().toString());
            payload.put("parametresJson", objectMapper.writeValueAsString(
                    Map.of("parcelId", job.getParcelId().toString(), "note", note)));
            payload.put("destinataires", List.of(job.getOwnerSubject()));
            MessageProperties props = new MessageProperties();
            props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            rabbitTemplate.send("ard.notifications", "notification.event",
                    new Message(objectMapper.writeValueAsBytes(payload), props));
        } catch (RuntimeException ignored) {
            // Notification delivery failure must not roll back the advisor's persisted decision.
        }
    }

    private CalculationStatusResponse response(ma.ardalkhair.irrigation.entities.IrrigationCalculationJob job) {
        return mapper.status(job, recommendations.findByCalculationJob_Id(job.getId()).orElse(null));
    }

    private static String advisorEmail(Jwt jwt) {
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        if (realm == null || !(realm.get("roles") instanceof Collection<?> roles)
                || !roles.contains("CONSEILLER_AGRICOLE")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte conseiller requis.");
        }
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) email = jwt.getClaimAsString("preferred_username");
        if (email == null || email.isBlank()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static IrrigationNotFoundException missing() {
        return new IrrigationNotFoundException("Calcul de l'irrigation introuvable.");
    }
}
