package ma.ardalkhair.history.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.ardalkhair.history.domain.HistoryEventRepository;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HistoryEventConsumerTest {
  @Test
  void duplicateDeliveryIsIgnoredByEventId() throws Exception {
    var repository = mock(HistoryEventRepository.class);
    when(repository.existsByEventId("event-1")).thenReturn(false, true);
    var consumer = new HistoryEventConsumer(repository, new ObjectMapper());
    var event = "{\"eventId\":\"event-1\",\"eventType\":\"DISEASE_PREDICTION\",\"userSubject\":\"user-1\",\"aggregateId\":\"prediction-1\",\"payload\":{\"score\":0.8}}";

    consumer.receive(event);
    consumer.receive(event);

    verify(repository, times(2)).existsByEventId("event-1");
    verify(repository, times(1)).save(any());
  }
}
