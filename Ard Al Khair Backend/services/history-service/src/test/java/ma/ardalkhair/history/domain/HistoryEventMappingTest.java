package ma.ardalkhair.history.domain;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class HistoryEventMappingTest {
  @Test
  void payloadIsMappedAsPostgresJson() throws NoSuchFieldException {
    var annotation = HistoryEvent.class.getDeclaredField("payloadJson").getAnnotation(JdbcTypeCode.class);

    assertEquals(SqlTypes.JSON, annotation.value());
    assertNotNull(HistoryEvent.class.getDeclaredField("eventId"));
  }
}
