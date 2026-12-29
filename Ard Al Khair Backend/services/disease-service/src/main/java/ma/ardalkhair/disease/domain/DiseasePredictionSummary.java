package ma.ardalkhair.disease.domain;

import java.time.Instant;
import java.util.UUID;

/** Lightweight history row: deliberately excludes the stored image bytes. */
public interface DiseasePredictionSummary {
  UUID getId();
  String getModelVersion();
  String getCulture();
  String getFarmId();
  String getParcelId();
  String getParcelName();
  String getReviewEmail();
  String getHumanClass();
  String getResultJson();
  Instant getCreatedAt();
  String getHumanDecision();
  String getHumanNote();
  Instant getHumanConfirmedAt();
}
