package ma.ardalkhair.history.messaging;
import com.fasterxml.jackson.databind.*; import ma.ardalkhair.history.domain.*; import org.springframework.amqp.rabbit.annotation.RabbitListener; import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets; import java.security.MessageDigest; import java.time.Instant;
@Component public class HistoryEventConsumer {
  private final HistoryEventRepository repository; private final ObjectMapper mapper;
  public HistoryEventConsumer(HistoryEventRepository r,ObjectMapper m){repository=r;mapper=m;}
  @RabbitListener(queues="history-service.events")
  public void receive(String raw)throws Exception{
    JsonNode n=mapper.readTree(raw);
    String type=required(n,"eventType"); String user=required(n,"userSubject"); String aggregate=first(text(n,"aggregateId"),text(n,"entityId"));
    String eventId=first(text(n,"eventId"),text(n,"sourceEventId"),aggregate == null ? null : type+":"+aggregate,sha256(raw));
    if(repository.existsByEventId(eventId)) return;
    String module=first(text(n,"module"),text(n,"sourceService"),type.split("_",2)[0]);
    try {
      repository.save(new HistoryEvent(user, type, aggregate, eventId, first(text(n,"eventVersion"),"1"), module,
        text(n,"actorId"), text(n,"actorType"), text(n,"entityType"), text(n,"entityId"), text(n,"farmId"),
        text(n,"parcelId"), text(n,"correlationId"), text(n,"status"), text(n,"description"),
          n.path("payload").isMissingNode() ? raw : n.path("payload").toString(), instant(n,"occurredAt")));
    } catch (org.springframework.dao.DataIntegrityViolationException error) {
      if (!repository.existsByEventId(eventId)) throw error;
    }
  }
  private static String required(JsonNode n,String name){String value=text(n,name); if(value==null) throw new IllegalArgumentException("Event field required: "+name); return value;}
  private static String text(JsonNode n,String name){String value=n.path(name).asText(null); return value==null||value.isBlank()?null:value;}
  private static String first(String... values){for(String value:values)if(value!=null)return value;return null;}
  private static Instant instant(JsonNode n,String name){String value=text(n,name); if(value==null)return null; try{return Instant.parse(value);}catch(Exception ignored){return null;}}
  private static String sha256(String raw)throws Exception{var digest=MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));var result=new StringBuilder("sha256:");for(byte b:digest)result.append(String.format("%02x",b));return result.toString();}
}
