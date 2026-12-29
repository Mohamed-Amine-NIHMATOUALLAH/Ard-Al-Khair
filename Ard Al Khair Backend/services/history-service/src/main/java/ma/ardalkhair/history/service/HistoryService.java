package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.ardalkhair.history.domain.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.*;

@Service
public class HistoryService {
  private final HistoryEventRepository events;
  private final StoredReportRepository reports;
  private final PdfReportService pdf;
  private final ReportNotificationPublisher notifications;
  private final ObjectMapper mapper;

  public HistoryService(HistoryEventRepository e, StoredReportRepository r, PdfReportService p, ReportNotificationPublisher n, ObjectMapper mapper) {
    events = e; reports = r; pdf = p; notifications = n; this.mapper = mapper;
  }

  public Page<HistoryEvent> events(String user, String eventType, String module, String action, String parcelId,
      String status, Instant from, Instant to, String search, boolean diagnostic, Pageable pageable) {
    Specification<HistoryEvent> specification = (root, query, builder) -> {
      var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
      predicates.add(builder.equal(root.get("userSubject"), user));
      if (diagnostic) {
        var reportType = builder.function("jsonb_extract_path_text", String.class, root.get("payloadJson"), builder.literal("reportType"));
        predicates.add(builder.or(builder.like(root.get("eventType"), "DISEASE\\_%", '\\'),
            builder.and(root.get("eventType").in("REPORT_GENERATED", "REPORT_DOWNLOADED"), builder.equal(reportType, "disease"))));
      }
      if (blankToNull(search) != null) {
        String term = "%" + search.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\")
            .replace("%", "\\%").replace("_", "\\_") + "%";
        var parcel = builder.function("jsonb_extract_path_text", String.class, root.get("payloadJson"), builder.literal("parcelName"));
        var disease = builder.function("jsonb_extract_path_text", String.class, root.get("payloadJson"), builder.literal("disease"));
        predicates.add(builder.or(builder.like(builder.lower(root.get("description")), term, '\\'),
            builder.like(builder.lower(parcel), term, '\\'), builder.like(builder.lower(disease), term, '\\')));
      }
      var normalizedEventType = blankToNull(eventType);
      if (normalizedEventType != null) predicates.add(builder.equal(root.get("eventType"), normalizedEventType));
      if (blankToNull(module) != null) predicates.add(builder.equal(root.get("module"), blankToNull(module)));
      if (blankToNull(action) != null) predicates.add(builder.equal(root.get("action"), blankToNull(action)));
      if (blankToNull(parcelId) != null) predicates.add(builder.equal(root.get("parcelId"), blankToNull(parcelId)));
      if (blankToNull(status) != null) predicates.add(builder.equal(root.get("status"), blankToNull(status)));
      if (from != null) predicates.add(builder.greaterThanOrEqualTo(root.get("occurredAt"), from));
      if (to != null) predicates.add(builder.lessThanOrEqualTo(root.get("occurredAt"), to));
      return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
    };
    return events.findAll(specification, pageable);
  }
  public Optional<HistoryEvent> event(String user, UUID id) { return events.findByIdAndUserSubject(id, user); }

  public List<StoredReport> reports(String u) { return reports.findTop100ByUserSubjectOrderByCreatedAtDesc(u); }
  public StoredReport report(String u, String type, String body) {
    return report(u, type, body, null);
  }
  public StoredReport report(String u, String type, String body, JsonNode diagnostic) {
    var reportId = UUID.randomUUID();
    var report = new StoredReport(reportId, u, type, type + "-report.pdf", pdf.generate("Rapport " + type, body, u, reportId));
    if (diagnostic != null) {
      report.attachDiagnostic(diagnostic.path("record").path("id").asText(null),
          diagnostic.path("parcelId").asText(null), diagnostic.path("parcelName").asText(null));
    } else if ("irrigation".equals(type)) {
      try {
        var content = mapper.readTree(body);
        report.attachParcel(content.path("parcelId").asText(null), content.path("parcelName").asText(null));
      } catch (Exception ignored) {
        // The PDF still records the submitted content; missing metadata stays explicit.
      }
    }
    var saved = reports.save(report);
    recordReportEvent(u, "REPORT_GENERATED", saved, "generated");
    notifications.publish(u, type, saved);
    return saved;
  }
  public Optional<StoredReport> download(String u, UUID id) {
    var report = reports.findByIdAndUserSubject(id, u);
    report.ifPresent(value -> {
      recordReportEvent(u, "REPORT_DOWNLOADED", value, "downloaded");
      notifications.publish(u, value.getReportType(), value, "REPORT_DOWNLOADED");
    });
    return report;
  }
  public Optional<StoredReport> report(String u, UUID id) { return reports.findByIdAndUserSubject(id, u); }
  private void recordReportEvent(String user, String type, StoredReport report, String action) {
    var eventId = type + ":" + report.getId();
    if (events.existsByEventId(eventId)) return;
    var payload = mapper.createObjectNode().put("reportId", report.getId().toString())
        .put("reportType", report.getReportType()).put("fileName", report.getFileName())
        .put("parcelName", report.getParcelName()).put("diagnosticId", report.getDiagnosticId());
    try {
      events.saveAndFlush(new HistoryEvent(user, type, report.getId().toString(), eventId, "history",
          report.getParcelId(), "COMPLETED", payload.toString()));
    } catch (DataIntegrityViolationException error) {
      if (!events.existsByEventId(eventId)) throw error;
    }
  }
  private String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }
}
