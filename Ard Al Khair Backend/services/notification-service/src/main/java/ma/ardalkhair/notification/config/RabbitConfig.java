package ma.ardalkhair.notification.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ : queues, exchanges, bindings et convertisseur JSON.
 * RabbitTemplate et SimpleRabbitListenerContainerFactory sont définis ici pour utiliser
 * JacksonJsonMessageConverter ; Spring Boot auto-configure ConnectionFactory.
 */
@Configuration(proxyBeanMethods = false)
public class RabbitConfig {

    public static final String NOTIFICATION_EXCHANGE    = "ard.notifications";
    public static final String NOTIFICATION_QUEUE       = "notification-service.events";
    public static final String NOTIFICATION_DLQ         = "notification-service.events.dlq";
    public static final String NOTIFICATION_ROUTING_KEY = "notification.event";

    @Bean
    DirectExchange notificationExchange() {
        return ExchangeBuilder.directExchange(NOTIFICATION_EXCHANGE).durable(true).build();
    }

    @Bean
    Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", NOTIFICATION_DLQ)
                .build();
    }

    @Bean
    Queue notificationDlq() {
        return QueueBuilder.durable(NOTIFICATION_DLQ).build();
    }

    @Bean
    Binding notificationBinding(Queue notificationQueue, DirectExchange notificationExchange) {
        return BindingBuilder.bind(notificationQueue)
                .to(notificationExchange).with(NOTIFICATION_ROUTING_KEY);
    }

    /** Convertisseur JSON utilisé par RabbitTemplate et les listeners. */
    @Bean
    JacksonJsonMessageConverter jacksonJsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    /**
     * Override RabbitTemplate pour utiliser le convertisseur Jackson.
     * ConnectionFactory vient de l'auto-configuration Spring Boot (RabbitAutoConfiguration).
     */
    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory cf, JacksonJsonMessageConverter conv) {
        var t = new RabbitTemplate(cf);
        t.setMessageConverter(conv);
        return t;
    }

    /**
     * Override SimpleRabbitListenerContainerFactory pour utiliser Jackson et l'ack manuel.
     */
    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory cf, JacksonJsonMessageConverter conv) {
        var f = new SimpleRabbitListenerContainerFactory();
        f.setConnectionFactory(cf);
        f.setMessageConverter(conv);
        f.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        f.setDefaultRequeueRejected(false);
        return f;
    }
}
