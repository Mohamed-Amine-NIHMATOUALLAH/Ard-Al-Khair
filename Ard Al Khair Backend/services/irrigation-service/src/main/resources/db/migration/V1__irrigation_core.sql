CREATE TABLE irrigation_calculation_job (
    id uuid PRIMARY KEY,
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    farm_id varchar(128) NOT NULL,
    crop_id varchar(128) NOT NULL,
    operation varchar(24) NOT NULL CHECK (operation IN
        ('FORECAST', 'WATER_NEEDS', 'RECOMMENDATION', 'SCHEDULE', 'RECALCULATE', 'SCENARIOS')),
    status varchar(32) NOT NULL CHECK (status IN
        ('QUEUED', 'PUBLISHED', 'COMPLETED', 'FAILED', 'EXPIRED')),
    scientific_outcome varchar(24) CHECK (scientific_outcome IN ('COMPLETED', 'ABSTAINED')),
    correlation_id varchar(128) NOT NULL,
    request_payload text NOT NULL,
    result_message_id varchar(128),
    error_code varchar(80),
    error_detail varchar(500),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    completed_at timestamptz,
    version bigint NOT NULL DEFAULT 0,
    CHECK (expires_at > created_at)
);
CREATE INDEX irrigation_job_owner_parcel_created_idx
    ON irrigation_calculation_job (owner_subject, parcel_id, created_at DESC);
CREATE INDEX irrigation_job_expiry_idx
    ON irrigation_calculation_job (status, expires_at);
CREATE INDEX irrigation_job_correlation_idx
    ON irrigation_calculation_job (correlation_id);

CREATE TABLE irrigation_recommendation (
    id uuid PRIMARY KEY,
    calculation_job_id uuid NOT NULL UNIQUE REFERENCES irrigation_calculation_job(id),
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    farm_id varchar(128) NOT NULL,
    crop_id varchar(128) NOT NULL,
    operation varchar(24) NOT NULL CHECK (operation IN
        ('FORECAST', 'WATER_NEEDS', 'RECOMMENDATION', 'SCHEDULE', 'RECALCULATE', 'SCENARIOS')),
    outcome varchar(24) NOT NULL CHECK (outcome IN ('COMPLETED', 'ABSTAINED')),
    response_json text NOT NULL,
    created_at timestamptz NOT NULL
);
CREATE INDEX irrigation_recommendation_owner_parcel_created_idx
    ON irrigation_recommendation (owner_subject, parcel_id, created_at DESC);

CREATE TABLE irrigation_plan (
    id uuid PRIMARY KEY,
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    farm_id varchar(128) NOT NULL,
    crop_id varchar(128) NOT NULL,
    recommendation_id uuid NOT NULL REFERENCES irrigation_recommendation(id),
    revises_plan_id uuid REFERENCES irrigation_plan(id),
    status varchar(24) NOT NULL CHECK (status IN ('PROPOSED', 'CONFIRMED', 'REJECTED', 'SUPERSEDED')),
    proposal_json text NOT NULL,
    creation_reason varchar(500),
    scheduled_start timestamptz,
    scheduled_end timestamptz,
    created_at timestamptz NOT NULL,
    confirmed_at timestamptz,
    decided_by varchar(255),
    decision_reason varchar(500),
    version bigint NOT NULL DEFAULT 0,
    CHECK (scheduled_start IS NULL OR scheduled_end IS NULL OR scheduled_end > scheduled_start)
);
CREATE INDEX irrigation_plan_owner_parcel_created_idx
    ON irrigation_plan (owner_subject, parcel_id, created_at DESC);
CREATE INDEX irrigation_plan_active_idx
    ON irrigation_plan (owner_subject, parcel_id, status);

CREATE TABLE irrigation_execution (
    id uuid PRIMARY KEY,
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    plan_id uuid REFERENCES irrigation_plan(id),
    executed_at timestamptz NOT NULL,
    net_dose_mm numeric(12, 4) NOT NULL CHECK (net_dose_mm >= 0),
    gross_dose_mm numeric(12, 4) NOT NULL CHECK (gross_dose_mm >= 0),
    volume_m3 numeric(16, 4) NOT NULL CHECK (volume_m3 >= 0),
    duration_minutes numeric(12, 2) NOT NULL CHECK (duration_minutes >= 0),
    method varchar(80) NOT NULL,
    notes varchar(1000),
    recorded_by varchar(255) NOT NULL,
    created_at timestamptz NOT NULL
);
CREATE INDEX irrigation_execution_owner_parcel_executed_idx
    ON irrigation_execution (owner_subject, parcel_id, executed_at DESC);
CREATE INDEX irrigation_execution_plan_idx ON irrigation_execution (plan_id);

CREATE TABLE irrigation_recalculation_settings (
    id uuid PRIMARY KEY,
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    enabled boolean NOT NULL DEFAULT false,
    interval_hours integer NOT NULL CHECK (interval_hours IN (6, 12, 24)),
    next_due_at timestamptz,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT irrigation_recalculation_owner_parcel_uq UNIQUE (owner_subject, parcel_id)
);

CREATE TABLE irrigation_recalculation_history (
    id uuid PRIMARY KEY,
    owner_subject varchar(255) NOT NULL,
    parcel_id uuid NOT NULL,
    previous_recommendation_id uuid REFERENCES irrigation_recommendation(id),
    calculation_job_id uuid REFERENCES irrigation_calculation_job(id),
    status varchar(32) NOT NULL CHECK (status IN
        ('SUBMITTED', 'COMPLETED', 'SKIPPED_NO_VERIFIED_INPUT', 'FAILED')),
    reason varchar(500) NOT NULL,
    created_at timestamptz NOT NULL
);
CREATE INDEX irrigation_recalculation_history_owner_parcel_idx
    ON irrigation_recalculation_history (owner_subject, parcel_id, created_at DESC);

CREATE TABLE irrigation_plan_history (
    id uuid PRIMARY KEY,
    plan_id uuid NOT NULL REFERENCES irrigation_plan(id),
    owner_subject varchar(255) NOT NULL,
    previous_status varchar(24),
    new_status varchar(24) NOT NULL,
    changed_by varchar(255) NOT NULL,
    reason varchar(500),
    changed_at timestamptz NOT NULL
);
CREATE INDEX irrigation_plan_history_owner_plan_idx
    ON irrigation_plan_history (owner_subject, plan_id, changed_at DESC);

CREATE TABLE irrigation_outbox_event (
    id uuid PRIMARY KEY,
    calculation_job_id uuid NOT NULL UNIQUE REFERENCES irrigation_calculation_job(id),
    routing_key varchar(160) NOT NULL,
    payload_json text NOT NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    available_at timestamptz NOT NULL,
    published_at timestamptz,
    failed_at timestamptz,
    last_error varchar(500),
    created_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0
);
CREATE INDEX irrigation_outbox_due_idx
    ON irrigation_outbox_event (available_at, created_at) WHERE published_at IS NULL;

CREATE TABLE irrigation_processed_message (
    idempotency_key varchar(160) PRIMARY KEY,
    message_id varchar(128),
    correlation_id varchar(128),
    payload_sha256 char(64) NOT NULL,
    disposition varchar(32) NOT NULL,
    received_at timestamptz NOT NULL
);
CREATE INDEX irrigation_processed_message_received_idx
    ON irrigation_processed_message (received_at DESC);
