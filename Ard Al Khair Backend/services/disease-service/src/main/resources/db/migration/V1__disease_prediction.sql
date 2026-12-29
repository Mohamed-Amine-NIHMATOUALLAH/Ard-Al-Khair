CREATE TABLE disease_prediction (
 id uuid PRIMARY KEY, user_subject varchar(255) NOT NULL, culture varchar(80),
 model_version varchar(32) NOT NULL, result_json jsonb NOT NULL, created_at timestamptz NOT NULL
);
CREATE INDEX idx_disease_prediction_user ON disease_prediction(user_subject, created_at DESC);
