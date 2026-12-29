package ma.ardalkhair.history.rest;

import ma.ardalkhair.history.domain.HistoryEvent;
import ma.ardalkhair.history.service.DiagnosticReportSource;
import ma.ardalkhair.history.service.HistoryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1/history", "/api/history"})
public class HistoryController {
    private final HistoryService service;
    private final DiagnosticReportSource diagnostic;

    public HistoryController(HistoryService service, DiagnosticReportSource diagnostic) {
        this.service = service;
        this.diagnostic = diagnostic;
    }

    @GetMapping
    public Page<HistoryEvent> events(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String eventType, @RequestParam(required = false) String module,
            @RequestParam(required = false) String action, @RequestParam(required = false) String parcelId,
            @RequestParam(required = false) String status, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean diagnosticOnly,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pagination invalide");
        }
        if ((search != null && search.length() > 150) || (from != null && to != null && from.isAfter(to))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filtres invalides");
        }
        return service.events(jwt.getSubject(), eventType, module, action, parcelId, status, from, to, search,
                diagnosticOnly, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
    }

    @GetMapping("/{id}")
    public ResponseEntity<HistoryEvent> event(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ResponseEntity.of(service.event(jwt.getSubject(), id));
    }

    @GetMapping("/me")
    public Page<HistoryEvent> me(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return events(jwt, null, null, null, null, null, null, null, null, false, page, size);
    }

    @GetMapping("/parcels/{parcelId}")
    public Page<HistoryEvent> parcel(@AuthenticationPrincipal Jwt jwt, @PathVariable String parcelId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return events(jwt, null, null, null, parcelId, null, null, null, null, false, page, size);
    }

    @GetMapping("/predictions")
    public Page<HistoryEvent> predictions(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return events(jwt, "DISEASE_PREDICTION", null, null, null, null, null, null, null, false, page, size);
    }

    @GetMapping("/reports")
    public List<ReportMetadata> reports(@AuthenticationPrincipal Jwt jwt) {
        return service.reports(jwt.getSubject()).stream()
                .map(report -> new ReportMetadata(report.getId(), report.getFileName(), report.getReportType(),
                        report.getCreatedAt(), report.getParcelName())).toList();
    }

    @PostMapping(value = "/reports/{type}", consumes = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<ReportCreated> create(@AuthenticationPrincipal Jwt jwt, @PathVariable String type, @RequestBody String body) {
        if (!type.equals("irrigation") && !type.equals("disease")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type de rapport inconnu");
        }
        var data = type.equals("disease") ? diagnostic.load(jwt, body) : null;
        var report = service.report(jwt.getSubject(), type, data == null ? body : data.toString(), data);
        return ResponseEntity.created(java.net.URI.create("/api/v1/history/reports/" + report.getId()))
                .body(new ReportCreated(report.getId(), report.getFileName()));
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.download(jwt.getSubject(), id).map(report -> ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + report.getFileName() + "\"")
                .body(report.getContent())).orElseGet(() -> ResponseEntity.notFound().build());
    }

    public record ReportCreated(UUID id, String fileName) {}
    public record ReportMetadata(UUID id, String fileName, String reportType, Instant createdAt, String parcelName) {}
}
