package ma.ardalkhair.disease.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import ma.ardalkhair.disease.domain.DiseasePrediction;
import ma.ardalkhair.disease.domain.DiseasePredictionSummary;
import ma.ardalkhair.disease.service.DiseasePredictionService;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/disease/predictions")
public class DiseasePredictionController {
    private static final long MAX_IMAGE_SIZE = 10_485_760;
    private final DiseasePredictionService service;
    private final ObjectMapper mapper;

    public DiseasePredictionController(DiseasePredictionService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PredictionResponse predict(@AuthenticationPrincipal Jwt jwt, @RequestPart MultipartFile image,
            @RequestPart(required = false) String culture, @RequestPart String parcelId) throws IOException {
        if (image.isEmpty() || image.getSize() > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sélectionnez une image de 10 Mio maximum");
        }
        if (culture != null && culture.length() > 80) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Culture invalide");
        }
        UUID id;
        try {
            id = UUID.fromString(parcelId);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sélectionnez une parcelle de votre compte");
        }
        byte[] bytes = image.getBytes();
        MediaType media = imageType(bytes);
        String filename = safeFilename(image.getOriginalFilename());
        return response(jwt, service.predict(jwt, bytes, filename, media, culture, id));
    }

    @GetMapping
    public List<PredictionResponse> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean assigned) {
        return service.list(jwt, assigned).stream().map(row -> fromSummary(row, assigned)).toList();
    }

    @GetMapping("/{id}")
    public PredictionResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return response(jwt, service.read(jwt, id));
    }

    @PutMapping("/{id}/review-assignment")
    public PredictionResponse refer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody ReviewAssignment request) {
        return response(jwt, service.refer(jwt, id, request.email()));
    }

    @PatchMapping("/{id}/human-confirmation")
    public PredictionResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody HumanConfirmationRequest request) {
        return response(jwt, service.confirm(jwt, id, request.confirmed(),
                request.confirmed() ? request.classification() : null, request.note()));
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var prediction = service.read(jwt, id);
        if (prediction.getImageData() == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(imageType(prediction.getImageData()))
                .header("X-Content-Type-Options", "nosniff")
                .body(prediction.getImageData());
    }

    @GetMapping("/{id}/report-data")
    public ResponseEntity<String> reportData(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) throws IOException {
        var prediction = service.read(jwt, id);
        var data = mapper.createObjectNode()
                .put("type", "disease").put("model", prediction.getModelVersion())
                .put("image", prediction.getImageFilename())
                .put("parcelId", prediction.getParcelId()).put("parcelName", prediction.getParcelName())
                .put("generatedAt", Instant.now().toString());
        data.set("prediction", mapper.readTree(prediction.getResultJson()));
        data.set("record", mapper.valueToTree(response(jwt, prediction)));
        if (prediction.getImageData() != null) {
            var photo = prediction.getImageData();
            data.put("imageDataUrl", "data:" + imageType(photo) + ";base64," + Base64.getEncoder().encodeToString(photo));
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .cacheControl(CacheControl.noStore()).body(data.toString());
    }

    private PredictionResponse response(Jwt jwt, DiseasePrediction p) {
        boolean owner = service.owns(jwt, p);
        return new PredictionResponse(p.getId(), p.getModelVersion(), p.getCulture(), p.getParcelId(),
                p.getParcelName(), p.getResultJson(), p.getCreatedAt(), imageUrl(p.getId()),
                p.getHumanDecision(), p.getHumanNote(), p.getHumanConfirmedAt(), p.getHumanClass(),
                owner ? p.getReviewEmail() : null, owner, service.canReview(jwt, p) && p.getHumanDecision() == null);
    }

    private static PredictionResponse fromSummary(DiseasePredictionSummary p, boolean assigned) {
        return new PredictionResponse(p.getId(), p.getModelVersion(), p.getCulture(), p.getParcelId(),
                p.getParcelName(), p.getResultJson(), p.getCreatedAt(), imageUrl(p.getId()),
                p.getHumanDecision(), p.getHumanNote(), p.getHumanConfirmedAt(), p.getHumanClass(),
                assigned ? null : p.getReviewEmail(), !assigned, assigned && p.getHumanDecision() == null);
    }

    private static String imageUrl(UUID id) { return "/api/v1/disease/predictions/" + id + "/image"; }

    private static String safeFilename(String original) {
        if (original == null || original.isBlank()) return "feuille";
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        return name.substring(0, Math.min(name.length(), 255));
    }

    static MediaType imageType(byte[] data) {
        if (data.length >= 3 && data[0] == (byte) 0xFF && data[1] == (byte) 0xD8 && data[2] == (byte) 0xFF) {
            return MediaType.IMAGE_JPEG;
        }
        if (data.length >= 8 && data[0] == (byte) 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            return MediaType.IMAGE_PNG;
        }
        if (data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return MediaType.parseMediaType("image/webp");
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formats acceptés : JPEG, PNG ou WEBP");
    }

    public record ReviewAssignment(@NotBlank @Email @Size(max = 254) String email) {}
    public record HumanConfirmationRequest(@NotNull Boolean confirmed, @Size(max = 160) String classification,
                                           @NotBlank @Size(max = 2000) String note) {}
    public record PredictionResponse(UUID id, String modelVersion, String culture, String parcelId, String parcelName,
                                     String result, Instant createdAt, String imageUrl, String humanDecision,
                                     String humanNote, Instant humanConfirmedAt, String humanClass,
                                     String reviewEmail, boolean owner, boolean canReview) {}
}
