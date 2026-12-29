ALTER TABLE history_event ADD COLUMN IF NOT EXISTS module varchar(80);
ALTER TABLE history_event ADD COLUMN IF NOT EXISTS action varchar(80);
ALTER TABLE history_event ADD COLUMN IF NOT EXISTS parcel_id varchar(80);
ALTER TABLE history_event ADD COLUMN IF NOT EXISTS status varchar(80);
CREATE INDEX IF NOT EXISTS idx_history_user_module_date ON history_event(user_subject,module,occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_history_user_parcel_date ON history_event(user_subject,parcel_id,occurred_at DESC);
