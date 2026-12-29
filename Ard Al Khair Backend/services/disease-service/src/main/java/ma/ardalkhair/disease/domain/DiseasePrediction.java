package ma.ardalkhair.disease.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "disease_prediction", indexes = @Index(name = "idx_disease_prediction_user", columnList = "user_subject,created_at"))
public class DiseasePrediction {
  @Id private UUID id;
  @Column(name="user_subject", nullable=false, length=255) private String userSubject;
  @Column(name="culture", length=80) private String culture;
  @Column(name="farm_id", length=120) private String farmId;
  @Column(name="parcel_id", length=120) private String parcelId;
  @Column(name="model_version", nullable=false, length=32) private String modelVersion;
  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name="result_json", nullable=false, columnDefinition="jsonb") private String resultJson;
  @Column(name="created_at", nullable=false) private Instant createdAt;
  @JdbcTypeCode(SqlTypes.LONGVARBINARY) @Column(name="image_data", columnDefinition="bytea") private byte[] imageData;
  @Column(name="image_filename", length=255) private String imageFilename;
  @Column(name="image_content_type", length=100) private String imageContentType;
  @Column(name="human_decision", length=20) private String humanDecision;
  @Column(name="human_note", length=2000) private String humanNote;
  @Column(name="human_confirmed_at") private Instant humanConfirmedAt;
  @Column(name="parcel_name", length=120) private String parcelName;
  @Column(name="review_email", length=254) private String reviewEmail;
  @Column(name="reviewed_by", length=255) private String reviewedBy;
  @Column(name="human_class", length=160) private String humanClass;
  protected DiseasePrediction() {}
  public DiseasePrediction(String userSubject, String culture, String resultJson) { this(userSubject,culture,null,null,resultJson,null,null,null); }
  public DiseasePrediction(String userSubject, String culture, String resultJson, byte[] imageData, String imageFilename, String imageContentType) { this(userSubject,culture,null,null,resultJson,imageData,imageFilename,imageContentType); }
  public DiseasePrediction(String userSubject, String culture, String farmId, String parcelId, String resultJson, byte[] imageData, String imageFilename, String imageContentType) { this.id=UUID.randomUUID(); this.userSubject=userSubject; this.culture=culture; this.farmId=farmId; this.parcelId=parcelId; this.modelVersion="V7.6-E3"; this.resultJson=resultJson; this.createdAt=Instant.now(); this.imageData=imageData; this.imageFilename=imageFilename; this.imageContentType=imageContentType; }
  public UUID getId(){return id;} public String getUserSubject(){return userSubject;} public String getCulture(){return culture;} public String getFarmId(){return farmId;} public String getParcelId(){return parcelId;} public String getModelVersion(){return modelVersion;} public String getResultJson(){return resultJson;} public Instant getCreatedAt(){return createdAt;}
  public byte[] getImageData(){return imageData;} public String getImageFilename(){return imageFilename;} public String getImageContentType(){return imageContentType;}
  public String getHumanDecision(){return humanDecision;} public String getHumanNote(){return humanNote;} public Instant getHumanConfirmedAt(){return humanConfirmedAt;}
  public void recordHumanDecision(boolean confirmed, String note){ humanDecision=confirmed ? "CONFIRMED" : "REJECTED"; humanNote=note; humanConfirmedAt=Instant.now(); }
  public String getParcelName() { return parcelName; }
  public void setParcelName(String parcelName) { this.parcelName = parcelName; }
  public String getReviewEmail() { return reviewEmail; }
  public void referTo(String email) { this.reviewEmail = email; }
  public String getReviewedBy() { return reviewedBy; }
  public String getHumanClass() { return humanClass; }
  public void decide(String reviewer, boolean confirmed, String classification, String note) {
    recordHumanDecision(confirmed, note);
    reviewedBy = reviewer;
    humanClass = classification;
  }
}
