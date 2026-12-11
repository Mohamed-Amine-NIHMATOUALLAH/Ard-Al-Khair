package ma.ardalkhair.irrigation.messaging;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import ma.ardalkhair.irrigation.repositories.IrrigationCalculationJobRepository;
import ma.ardalkhair.irrigation.repositories.IrrigationRecommendationRepository;
import ma.ardalkhair.irrigation.repositories.ProcessedMessageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.ObjectMapper;

class IrrigationMessageProcessorTest {
    private final IrrigationCalculationJobRepository jobs = mock(IrrigationCalculationJobRepository.class);
    private final IrrigationRecommendationRepository recommendations =
            mock(IrrigationRecommendationRepository.class);
    private final ProcessedMessageRepository processedMessages = mock(ProcessedMessageRepository.class);
    private final QuarantinePublisher quarantine = mock(QuarantinePublisher.class);
    private final IrrigationMessageProcessor processor = new IrrigationMessageProcessor(
            jobs, recommendations, processedMessages, quarantine, new ObjectMapper());

    @Test
    void invalidResultIsReliablyTransferredToQuarantine() throws Exception {
        when(processedMessages.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        MessageProperties properties = new MessageProperties();
        properties.setMessageId("invalid-result");
        properties.setCorrelationId("correlation");
        Message message = new Message("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8), properties);

        processor.processResult(message, "irrigation.engine.results");

        verify(quarantine).transfer(eq(message), eq("irrigation.engine.results"),
                eq("contract_or_properties_mismatch"));
        verify(processedMessages).save(any());
        verify(jobs, never()).findById(any());
    }
}
