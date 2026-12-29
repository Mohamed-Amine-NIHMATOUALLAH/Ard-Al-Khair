package ma.ardalkhair.notification.messaging;

import ma.ardalkhair.notification.config.RabbitConfig;
import ma.ardalkhair.notification.services.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest(properties = {"spring.profiles.active=docker", "eureka.client.enabled=false"})
class ReportNotificationIT {
    @Container static final PostgreSQLContainer pg = new PostgreSQLContainer("postgres:17.12");
    @Container static final RabbitMQContainer broker = new RabbitMQContainer("rabbitmq:4.1-management-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
        r.add("spring.rabbitmq.host", broker::getHost);
        r.add("spring.rabbitmq.port", broker::getAmqpPort);
        r.add("spring.rabbitmq.username", broker::getAdminUsername);
        r.add("spring.rabbitmq.password", broker::getAdminPassword);
        r.add("spring.rabbitmq.virtual-host", () -> "/");
    }

    @Autowired RabbitTemplate rabbit;
    @Autowired NotificationService notifications;
    @Autowired WebApplicationContext context;

    @Test
    void generationEtTelechargementRestentDistinctsEtPrivesApresRejeu() throws Exception {
        var owner = UUID.randomUUID();
        var report = UUID.randomUUID();
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        var user = jwt().jwt(j -> j.subject(owner.toString()));
        var other = jwt().jwt(j -> j.subject(UUID.randomUUID().toString()));
        String base = "/api/v1/notifications";
        mvc.perform(get(base)).andExpect(status().isUnauthorized());
        for (var action : new String[]{"generated", "downloaded"}) {
            var event = "REPORT_" + action.toUpperCase(java.util.Locale.ROOT);
            var source = UUID.nameUUIDFromBytes((event + ":" + report).getBytes(StandardCharsets.UTF_8));
            var json = """
                {"version":"1","serviceProducteur":"history-service","typeEvenement":"%s",
                 "cleIdempotence":"report_%s:%s","sourceEvenementId":"%s","destinataires":["%s"],
                 "referenceObjet":"%s","correlationId":"%s","priorite":"INFO","typeNotification":"DIAGNOSTIC",
                 "titreKey":"report.%s.title","messageKey":"report.%s.message",
                 "parametresJson":"{\\"reportType\\":\\"disease\\",\\"fileName\\":\\"disease-report.pdf\\"}"}
                """.formatted(event, action, report, source, owner, report, report, action, action);
            var props = new MessageProperties();
            props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            for (int i = 0; i < 2; i++) {
                rabbit.send(RabbitConfig.NOTIFICATION_EXCHANGE, RabbitConfig.NOTIFICATION_ROUTING_KEY,
                        new Message(json.getBytes(StandardCharsets.UTF_8), props));
            }
        }
        await().atMost(Duration.ofSeconds(12)).until(() -> notifications.compterNonLues(owner) == 2);
        var rows = notifications.lister(owner, null, null, null, 0, 20).notifications();
        assertThat(rows).extracting("titreKey").containsExactlyInAnyOrder("report.generated.title", "report.downloaded.title");
        assertThat(rows).allMatch(n -> report.toString().equals(n.referenceObjet()));
        mvc.perform(get(base).with(user)).andExpect(jsonPath("$.total").value(2));
        mvc.perform(get(base).with(other)).andExpect(jsonPath("$.total").value(0));
        String item = base + "/" + rows.getFirst().id();
        mvc.perform(get(item).with(other)).andExpect(status().isForbidden());
        mvc.perform(patch(item + "/read").with(other)).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            mvc.perform(patch(item + "/read").with(user)).andExpect(jsonPath("$.statut").value("LUE"));
        }
        mvc.perform(get(base + "/unread-count").with(user)).andExpect(jsonPath("$.count").value(1));
        mvc.perform(get(base + "/unread-count").with(other)).andExpect(jsonPath("$.count").value(0));
        assertThat(rabbit.execute(c -> c.messageCount(RabbitConfig.NOTIFICATION_DLQ)).longValue()).isZero();
    }
}
