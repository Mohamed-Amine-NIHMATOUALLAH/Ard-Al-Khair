ALTER TABLE stored_report
  ADD COLUMN parcel_id varchar(120),
  ADD COLUMN parcel_name varchar(120),
  ADD COLUMN diagnostic_id varchar(80);
CREATE INDEX idx_history_user_type_date ON history_event (user_subject, event_type, occurred_at DESC);
