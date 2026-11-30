CREATE TABLE access_account_audit (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid NOT NULL REFERENCES access_account(id),
    account_id uuid NOT NULL REFERENCES access_account(id),
    action varchar(64) NOT NULL,
    occurred_at timestamptz NOT NULL,
    result varchar(24) NOT NULL,
    correlation_id uuid NOT NULL
);

CREATE INDEX access_account_audit_resource_idx
    ON access_account_audit (account_id, occurred_at);
