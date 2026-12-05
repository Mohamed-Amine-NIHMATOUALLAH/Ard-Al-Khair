CREATE TABLE access_outbox_operation (
    id uuid PRIMARY KEY,
    operation_type varchar(64) NOT NULL,
    account_id uuid REFERENCES access_account(id),
    idempotency_key varchar(160) NOT NULL UNIQUE,
    status varchar(16) NOT NULL CHECK (status IN ('PENDING','PROCESSING','COMPLETED','DEAD')),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    last_error varchar(512),
    correlation_id uuid NOT NULL,
    version bigint NOT NULL DEFAULT 0
);
CREATE INDEX access_outbox_ready_idx ON access_outbox_operation(status, next_attempt_at);
