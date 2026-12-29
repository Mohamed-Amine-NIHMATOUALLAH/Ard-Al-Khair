package ma.ardalkhair.sensor.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

@Component
public class OutboxDispatcher {
    private final OutboxEventRepository events; private final RabbitTemplate rabbit;
    public OutboxDispatcher(OutboxEventRepository events, RabbitTemplate rabbit){this.events=events;this.rabbit=rabbit;}
    @Scheduled(fixedDelayString="${ard.history.outbox.poll-delay-ms:5000}")
    @Transactional public void dispatchDue(){events.findByPublishedAtIsNullAndFailedAtIsNullAndAvailableAtBeforeOrderByCreatedAtAsc(Instant.now(), PageRequest.of(0,20)).forEach(this::dispatch);}
    private void dispatch(OutboxEvent event){
        try { var p=new MessageProperties(); p.setContentType(MessageProperties.CONTENT_TYPE_JSON); p.setDeliveryMode(MessageDeliveryMode.PERSISTENT); p.setMessageId(event.getId().toString());
            rabbit.send("ard.history","history.event",new Message(event.getPayloadJson().getBytes(StandardCharsets.UTF_8),p)); event.markPublished(Instant.now());
        } catch(Exception failure){int attempt=event.getAttempts()+1; if(attempt>=5) event.markFailed(Instant.now()); else event.recordFailure(message(failure),Instant.now().plusSeconds(Math.min(60,1L<<attempt)));}
    }
    private static String message(Exception failure){var m=failure.getMessage();return m==null?failure.getClass().getSimpleName():m.substring(0,Math.min(500,m.length()));}
}
