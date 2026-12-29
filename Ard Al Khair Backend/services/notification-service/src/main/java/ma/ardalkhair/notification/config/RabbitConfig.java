package ma.ardalkhair.notification.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;

/**
 * Configuration RabbitMQ : queues, exchanges, bindings et convertisseur JSON.
 * RabbitTemplate et SimpleRabbitListenerContainerFactory sont définis ici pour utiliser
 * JacksonJsonMessageConverter ; Spring Boot auto-configure ConnectionFactory.
 */
@Configuration(proxyBeanMethods = false)
@EnableRabbit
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
    ConnectionFactory rabbitConnectionFactory(
            @Value("${spring.rabbitmq.host}") String host,
            @Value("${spring.rabbitmq.port:5672}") int port,
            @Value("${spring.rabbitmq.username}") String username,
            @Value("${spring.rabbitmq.password}") String password,
            @Value("${spring.rabbitmq.virtual-host:/}") String vhost) {
        var factory = new CachingConnectionFactory(host, port);
        factory.setUsername(username);
        factory.setPassword(password);
        factory.setVirtualHost(vhost);
        return factory;
    }

    @Bean
    RabbitTemplate rabbitTemplate(ConnectionFactory cf, JacksonJsonMessageConverter conv) {
        var t = new RabbitTemplate(cf);
        t.setMessageConverter(conv);
        return t;
    }

    @Bean
    RabbitAdmin rabbitAdmin(ConnectionFactory cf) {
        return new RabbitAdmin(cf);
    }

    @Bean
    Object rabbitTopology(RabbitAdmin admin,
                          @Qualifier("notificationExchange") DirectExchange exchange,
                          @Qualifier("notificationQueue") Queue queue,
                          @Qualifier("notificationDlq") Queue dlq,
                          @Qualifier("notificationBinding") Binding binding) {
        admin.declareExchange(exchange);
        admin.declareQueue(queue);
        admin.declareQueue(dlq);
        admin.declareBinding(binding);
        return new Object();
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
