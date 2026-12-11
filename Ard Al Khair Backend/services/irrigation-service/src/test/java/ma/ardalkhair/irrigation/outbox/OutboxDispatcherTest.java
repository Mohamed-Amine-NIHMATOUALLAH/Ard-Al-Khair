package ma.ardalkhair.irrigation.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.irrigation.entities.IrrigationCalculationJob;
import ma.ardalkhair.irrigation.entities.OutboxEvent;
import ma.ardalkhair.irrigation.enums.CalculationOperation;
import ma.ardalkhair.irrigation.enums.CalculationStatus;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import tools.jackson.databind.ObjectMapper;

class OutboxDispatcherTest {
    private final OutboxEventRepository events = mock(OutboxEventRepository.class);
    private final IrrigationCalculationJobRepository jobs = mock(IrrigationCalculationJobRepository.class);
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final TransactionStatus transactionStatus = mock(TransactionStatus.class);

    @Test
    void scheduledDispatchPersistsRetryStateInsideTransaction() {
        UUID jobId = UUID.randomUUID();
        Instant now = Instant.now();
        OutboxEvent event = new OutboxEvent(UUID.randomUUID(), jobId, "irrigation.engine.request",
                "{\"correlation_id\":\"correlation\"}", now.minusSeconds(1));
        IrrigationCalculationJob job = new IrrigationCalculationJob(jobId, "owner", UUID.randomUUID(),
                "farm", "crop", CalculationOperation.FORECAST, "correlation", "{}", now.minusSeconds(1),
                now.plusSeconds(600));
        when(events.findByPublishedAtIsNullAndFailedAtIsNullAndAvailableAtBeforeOrderByCreatedAtAsc(
                any(Instant.class), any()))
                .thenReturn(List.of(event));
        when(events.findById(event.getId())).thenReturn(Optional.of(event));
        when(jobs.findById(jobId)).thenReturn(Optional.of(job));
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(transactionStatus);
        doThrow(new IllegalStateException("broker unavailable"))
                .when(rabbitTemplate).send(eq("irrigation.engine"), eq("irrigation.engine.request"),
                        any(Message.class), any(CorrelationData.class));

        OutboxDispatcher dispatcher = new OutboxDispatcher(events, jobs, rabbitTemplate, new ObjectMapper(),
                transactionManager, java.time.Duration.ofSeconds(1), 5);
        dispatcher.dispatchDue();

        assertEquals(1, event.getAttempts());
        assertEquals(CalculationStatus.QUEUED, job.getStatus());
        verify(transactionManager).commit(transactionStatus);
    }
}
