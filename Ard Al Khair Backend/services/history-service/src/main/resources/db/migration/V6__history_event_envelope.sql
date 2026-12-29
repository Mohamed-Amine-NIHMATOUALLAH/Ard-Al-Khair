ALTER TABLE history_event
  ADD COLUMN IF NOT EXISTS event_version varchar(20),
  ADD COLUMN IF NOT EXISTS source_service varchar(80),
  ADD COLUMN IF NOT EXISTS received_at timestamptz,
  ADD COLUMN IF NOT EXISTS actor_id varchar(255),
  ADD COLUMN IF NOT EXISTS actor_type varchar(40),
  ADD COLUMN IF NOT EXISTS entity_type varchar(80),
  ADD COLUMN IF NOT EXISTS entity_id varchar(80),
  ADD COLUMN IF NOT EXISTS farm_id varchar(120),
  ADD COLUMN IF NOT EXISTS correlation_id varchar(120),
  ADD COLUMN IF NOT EXISTS description varchar(500);

UPDATE history_event
SET event_version = COALESCE(event_version, '1'),
    source_service = COALESCE(source_service, module),
    received_at = COALESCE(received_at, occurred_at),
    entity_id = COALESCE(entity_id, aggregate_id),
    entity_type = COALESCE(entity_type, CASE WHEN event_type LIKE 'DISEASE_%' THEN 'DiseasePrediction' ELSE NULL END),
    description = COALESCE(description, action);

CREATE INDEX IF NOT EXISTS idx_history_user_farm_date
  ON history_event(user_subject, farm_id, occurred_at DESC);
