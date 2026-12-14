package ma.ardalkhair.irrigation.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;

@Configuration(proxyBeanMethods = false)
@EnableRabbit
public class RabbitConfiguration {
    public static final String QUARANTINE_QUEUE = "irrigation.service.quarantine";
    public static final String RESULTS_QUEUE = "irrigation.service.results";
    public static final String ENGINE_FAILURES_QUEUE = "irrigation.service.engine.dlq";
    public static final String ENGINE_EXCHANGE = "irrigation.engine";

    @Bean
    RabbitAdmin irrigationRabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    Queue irrigationQuarantineQueue() {
        return new Queue(QUARANTINE_QUEUE, true, false, false);
    }

    @Bean
    TopicExchange irrigationEngineExchange() {
        return new TopicExchange(ENGINE_EXCHANGE, true, false);
    }

    @Bean
    Queue irrigationServiceResultsQueue(
            @Value("${ard.irrigation.results-queue:" + RESULTS_QUEUE + "}") String name) {
        return new Queue(name, true, false, false);
    }

    @Bean
    Binding irrigationServiceResultsBinding(Queue irrigationServiceResultsQueue,
            TopicExchange irrigationEngineExchange) {
        return BindingBuilder.bind(irrigationServiceResultsQueue)
                .to(irrigationEngineExchange).with("irrigation.engine.result");
    }

    @Bean
    Queue irrigationServiceEngineFailuresQueue(
            @Value("${ard.irrigation.dead-letter-queue:" + ENGINE_FAILURES_QUEUE + "}") String name) {
        return new Queue(name, true, false, false);
    }

    @Bean
    Binding irrigationServiceEngineFailuresBinding(Queue irrigationServiceEngineFailuresQueue,
            TopicExchange irrigationEngineExchange) {
        return BindingBuilder.bind(irrigationServiceEngineFailuresQueue)
                .to(irrigationEngineExchange).with("irrigation.engine.dlq");
    }

    @Bean
    SimpleRabbitListenerContainerFactory irrigationListenerFactory(ConnectionFactory connectionFactory) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(1);
        factory.setConcurrentConsumers(1);
        factory.setMaxConcurrentConsumers(1);
        factory.setDefaultRequeueRejected(true);
        return factory;
    }
}
