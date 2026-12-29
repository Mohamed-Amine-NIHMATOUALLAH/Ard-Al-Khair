package ma.ardalkhair.history.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="history_event", indexes=@Index(name="idx_history_user_date", columnList="user_subject,occurred_at"))
public class HistoryEvent {
  @Id private UUID id;
  @Column(name="user_subject", nullable=false) private String userSubject;
  @Column(name="event_type", nullable=false, length=80) private String eventType;
  @Column(name="aggregate_id", length=80) private String aggregateId;
  @Column(name="event_id", length=120, unique=true) private String eventId;
  @Column(name="event_version", length=20) private String eventVersion;
  @Column(name="source_service", length=80) private String sourceService;
  @Column(name="module", length=80) private String module;
  @Column(name="action", length=80) private String action;
  @Column(name="parcel_id", length=80) private String parcelId;
  @Column(name="status", length=80) private String status;
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name="payload_json", nullable=false, columnDefinition="jsonb") private String payloadJson;
  @Column(name="occurred_at", nullable=false) private Instant occurredAt;
  @Column(name="received_at") private Instant receivedAt;
  @Column(name="actor_id", length=255) private String actorId;
  @Column(name="actor_type", length=40) private String actorType;
  @Column(name="entity_type", length=80) private String entityType;
  @Column(name="entity_id", length=80) private String entityId;
  @Column(name="farm_id", length=120) private String farmId;
  @Column(name="correlation_id", length=120) private String correlationId;
  @Column(name="description", length=500) private String description;

  protected HistoryEvent(){}
  public HistoryEvent(String u, String t, String a, String event, String moduleName, String parcel, String state, String p){
    id=UUID.randomUUID(); userSubject=u; eventType=t; aggregateId=a; eventId=event; eventVersion="1"; sourceService=moduleName; module=moduleName; action=t; entityId=a; parcelId=parcel; status=state; description=t; payloadJson=p; occurredAt=Instant.now(); receivedAt=occurredAt;
  }
  public HistoryEvent(String user, String type, String aggregate, String event, String version, String source,
                      String actor, String actorKind, String entity, String entityKey, String farm, String parcel,
                      String correlation, String state, String descriptionText, String payload, Instant occurred) {
    this(user, type, aggregate, event, source, parcel, state, payload);
    eventVersion=version == null ? "1" : version;
    sourceService=source;
    actorId=actor;
    actorType=actorKind;
    entityType=entity;
    entityId=entityKey == null ? aggregate : entityKey;
    farmId=farm;
    correlationId=correlation;
    description=descriptionText;
    occurredAt=occurred == null ? Instant.now() : occurred;
    receivedAt=Instant.now();
  }
  public UUID getId(){return id;}
  public String getUserSubject(){return userSubject;}
  public String getEventType(){return eventType;}
  public String getAggregateId(){return aggregateId;}
  public String getEventId(){return eventId;}
  public String getEventVersion(){return eventVersion;}
  public String getSourceService(){return sourceService;}
  public String getModule(){return module;}
  public String getAction(){return action;}
  public String getParcelId(){return parcelId;}
  public String getStatus(){return status;}
  public String getPayloadJson(){return payloadJson;}
  public Instant getOccurredAt(){return occurredAt;}
  public Instant getReceivedAt(){return receivedAt;}
  public String getActorId(){return actorId;}
  public String getActorType(){return actorType;}
  public String getEntityType(){return entityType;}
  public String getEntityId(){return entityId;}
  public String getFarmId(){return farmId;}
  public String getCorrelationId(){return correlationId;}
  public String getDescription(){return description;}
}
