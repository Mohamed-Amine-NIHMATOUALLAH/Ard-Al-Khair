ALTER TABLE disease_prediction
  ADD COLUMN parcel_name varchar(120),
  ADD COLUMN review_email varchar(254),
  ADD COLUMN reviewed_by varchar(255),
  ADD COLUMN human_class varchar(160);
CREATE INDEX idx_disease_review_email ON disease_prediction(review_email, created_at DESC)
  WHERE review_email IS NOT NULL;

CREATE TABLE disease_event_outbox (
  id uuid PRIMARY KEY,
  exchange_name varchar(80) NOT NULL,
  routing_key varchar(80) NOT NULL,
  payload text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
  available_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
  attempts integer NOT NULL DEFAULT 0
);
CREATE INDEX idx_disease_outbox_due ON disease_event_outbox(available_at, created_at);
