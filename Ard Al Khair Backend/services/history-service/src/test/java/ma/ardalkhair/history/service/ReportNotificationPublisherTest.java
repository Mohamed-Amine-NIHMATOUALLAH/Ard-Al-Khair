package ma.ardalkhair.history.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.ardalkhair.history.domain.StoredReport;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.Message;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportNotificationPublisherTest {
  @Test
  void publishesNotificationForAuthenticatedUuid() {
    var rabbit = mock(RabbitTemplate.class);
    var publisher = new ReportNotificationPublisher(rabbit, new ObjectMapper());
    var report = new StoredReport(UUID.randomUUID().toString(), "disease", "disease-report.pdf", new byte[]{1});

    publisher.publish(UUID.randomUUID().toString(), "disease", report);

    var message = org.mockito.ArgumentCaptor.forClass(Message.class);
    verify(rabbit).send(eq("ard.notifications"), eq("notification.event"), message.capture());
    org.junit.jupiter.api.Assertions.assertEquals(
        "application/json", message.getValue().getMessageProperties().getContentType());
    var body = new String(message.getValue().getBody(), java.nio.charset.StandardCharsets.UTF_8);
    org.junit.jupiter.api.Assertions.assertTrue(body.contains("REPORT_GENERATED"), body);
  }

  @Test
  void doesNotInventNotificationRecipientForLocalDemoSubject() {
    var rabbit = mock(RabbitTemplate.class);
    var publisher = new ReportNotificationPublisher(rabbit, new ObjectMapper());

    publisher.publish("local-demo-user", "disease", new StoredReport("local-demo-user", "disease", "disease-report.pdf", new byte[]{1}));

    verifyNoInteractions(rabbit);
  }
}
