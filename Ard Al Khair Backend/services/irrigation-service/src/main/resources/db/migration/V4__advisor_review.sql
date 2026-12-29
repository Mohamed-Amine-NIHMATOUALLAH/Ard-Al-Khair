ALTER TABLE irrigation_calculation_job
    ADD COLUMN review_email varchar(254),
    ADD COLUMN human_decision varchar(16),
    ADD COLUMN human_note varchar(2000),
    ADD COLUMN reviewed_by varchar(255),
    ADD COLUMN reviewed_at timestamptz;

CREATE INDEX irrigation_job_review_email_created_idx
    ON irrigation_calculation_job (review_email, created_at DESC);
