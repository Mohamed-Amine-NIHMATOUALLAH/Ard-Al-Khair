ALTER TABLE disease_prediction
  ADD COLUMN IF NOT EXISTS farm_id varchar(120),
  ADD COLUMN IF NOT EXISTS parcel_id varchar(120);

CREATE INDEX IF NOT EXISTS idx_disease_prediction_user_parcel
  ON disease_prediction(user_subject, parcel_id, created_at DESC);
