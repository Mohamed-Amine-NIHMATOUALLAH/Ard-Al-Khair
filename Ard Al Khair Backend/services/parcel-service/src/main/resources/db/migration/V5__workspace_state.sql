CREATE TABLE workspace_state (
    owner_subject varchar(255) PRIMARY KEY,
    payload jsonb NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
