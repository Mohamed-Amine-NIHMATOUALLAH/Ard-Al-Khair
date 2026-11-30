ALTER TABLE access_account
    ADD COLUMN verified_email varchar(320),
    ADD COLUMN verified_email_issued_at timestamptz,
    ADD CONSTRAINT access_account_email_attestation_pair
        CHECK ((verified_email IS NULL) = (verified_email_issued_at IS NULL));

CREATE UNIQUE INDEX access_account_verified_email_uk
    ON access_account (lower(verified_email))
    WHERE verified_email IS NOT NULL;

CREATE UNIQUE INDEX access_account_email_confirmation_uk
    ON access_account_audit (account_id, correlation_id)
    WHERE action = 'CONFIRM_EMAIL_CHANGE';

CREATE TABLE access_email_change_intent (
    correlation_id uuid PRIMARY KEY,
    account_id uuid NOT NULL REFERENCES access_account(id),
    previous_email varchar(320) NOT NULL,
    expires_at timestamptz NOT NULL
);

CREATE INDEX access_email_change_intent_owner_idx
    ON access_email_change_intent (account_id, expires_at);
