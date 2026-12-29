ALTER TABLE history_event ADD COLUMN IF NOT EXISTS event_id varchar(120);
UPDATE history_event SET event_id = event_type || ':' || aggregate_id WHERE event_id IS NULL AND aggregate_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_history_event_event_id ON history_event(event_id) WHERE event_id IS NOT NULL;
