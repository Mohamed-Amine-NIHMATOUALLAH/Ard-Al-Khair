package ma.ardalkhair.irrigation.messaging;

import com.rabbitmq.client.Channel;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class IrrigationResultListener {
    private static final Logger logger = LoggerFactory.getLogger(IrrigationResultListener.class);
    private final IrrigationMessageProcessor processor;
    private final String resultQueue;
    private final String deadLetterQueue;

    public IrrigationResultListener(IrrigationMessageProcessor processor,
            @Value("${ard.irrigation.results-queue:irrigation.service.results}") String resultQueue,
            @Value("${ard.irrigation.dead-letter-queue:irrigation.service.engine.dlq}") String deadLetterQueue) {
        this.processor = processor;
        this.resultQueue = resultQueue;
        this.deadLetterQueue = deadLetterQueue;
    }

    @RabbitListener(queues = "${ard.irrigation.results-queue:irrigation.service.results}",
            containerFactory = "irrigationListenerFactory")
    public void result(Message message, Channel channel) throws IOException {
        process(message, channel, resultQueue, true);
    }

    @RabbitListener(queues = "${ard.irrigation.dead-letter-queue:irrigation.service.engine.dlq}",
            containerFactory = "irrigationListenerFactory")
    public void deadLetter(Message message, Channel channel) throws IOException {
        process(message, channel, deadLetterQueue, false);
    }

    private void process(Message message, Channel channel, String queue, boolean isResult) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            if (isResult) processor.processResult(message, queue);
            else processor.processDeadLetter(message, queue);
            channel.basicAck(deliveryTag, false);
        } catch (Exception exception) {
            logger.error("Could not durably process AMQP {} message; requeueing",
                    isResult ? "result" : "dead-letter", exception);
            channel.basicNack(deliveryTag, false, true);
        }
    }
}
