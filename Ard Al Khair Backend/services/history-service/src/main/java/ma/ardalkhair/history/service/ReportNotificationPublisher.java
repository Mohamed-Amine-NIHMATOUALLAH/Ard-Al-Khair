package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.ardalkhair.history.domain.StoredReport;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class ReportNotificationPublisher {
  private final RabbitTemplate rabbit;
  private final ObjectMapper mapper;
  public ReportNotificationPublisher(RabbitTemplate rabbit, ObjectMapper mapper) { this.rabbit = rabbit; this.mapper = mapper; }
  public void publish(String subject, String reportType, StoredReport report) {
    publish(subject, reportType, report, "REPORT_GENERATED");
  }
  public void publish(String subject, String reportType, StoredReport report, String eventType) {
    try {
      var recipient = UUID.fromString(subject);
      var event = mapper.createObjectNode()
          .put("version", "1")
          .put("cleIdempotence", eventType.toLowerCase(java.util.Locale.ROOT) + ":" + report.getId())
          .put("sourceEvenementId", UUID.nameUUIDFromBytes((eventType + ":" + report.getId()).getBytes(StandardCharsets.UTF_8)).toString())
          .put("serviceProducteur", "history-service")
          .put("typeEvenement", eventType)
          .put("typeNotification", reportType.equals("disease") ? "DIAGNOSTIC" : "IRRIGATION")
          .put("priorite", "INFO")
          .put("titreKey", eventType.equals("REPORT_DOWNLOADED") ? "report.downloaded.title" : "report.generated.title")
          .put("messageKey", eventType.equals("REPORT_DOWNLOADED") ? "report.downloaded.message" : "report.generated.message")
          .put("parametresJson", "{\"reportType\":\"" + reportType + "\",\"fileName\":\"" + report.getFileName() + "\"}")
          .put("referenceObjet", report.getId().toString())
          .put("correlationId", report.getId().toString());
      event.putArray("destinataires").add(recipient.toString());
      var properties = new MessageProperties();
      properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
      rabbit.send("ard.notifications", "notification.event",
          new Message(event.toString().getBytes(StandardCharsets.UTF_8), properties));
    } catch (IllegalArgumentException ignored) { }
  }
}
