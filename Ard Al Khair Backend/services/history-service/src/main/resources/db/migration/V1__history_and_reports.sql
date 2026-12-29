CREATE TABLE history_event (id uuid PRIMARY KEY,user_subject varchar(255) NOT NULL,event_type varchar(80) NOT NULL,aggregate_id varchar(80),payload_json jsonb NOT NULL,occurred_at timestamptz NOT NULL);
CREATE INDEX idx_history_user_date ON history_event(user_subject,occurred_at DESC);
CREATE TABLE stored_report (id uuid PRIMARY KEY,user_subject varchar(255) NOT NULL,report_type varchar(32) NOT NULL,file_name varchar(255) NOT NULL,content bytea NOT NULL,created_at timestamptz NOT NULL);
CREATE INDEX idx_report_user_date ON stored_report(user_subject,created_at DESC);
