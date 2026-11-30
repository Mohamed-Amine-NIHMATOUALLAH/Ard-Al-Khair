CREATE FUNCTION bootstrap_first_administrator(expected_issuer text, expected_subject text, request_id uuid)
RETURNS text
LANGUAGE plpgsql
SECURITY INVOKER
AS $bootstrap$
DECLARE
    candidate access_account%ROWTYPE;
BEGIN
    SELECT * INTO candidate FROM access_account
    WHERE issuer = expected_issuer AND keycloak_id = expected_subject FOR UPDATE;

    IF NOT FOUND OR candidate.statut <> 'ACTIF' THEN
        RAISE EXCEPTION 'BOOTSTRAP_CANDIDATE_NOT_ACTIVE' USING ERRCODE = '23514';
    END IF;

    UPDATE access_administrator_guard SET revision = revision + 1 WHERE singleton;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'ADMINISTRATOR_GUARD_MISSING';
    END IF;

    IF candidate.role = 'ADMINISTRATEUR' THEN
        RETURN 'ALREADY_INITIALIZED';
    END IF;
    IF EXISTS (SELECT 1 FROM access_account WHERE role = 'ADMINISTRATEUR') THEN
        RAISE EXCEPTION 'BOOTSTRAP_ALREADY_USED' USING ERRCODE = '23514';
    END IF;
    IF candidate.role <> 'AGRICULTEUR' THEN
        RAISE EXCEPTION 'BOOTSTRAP_CANDIDATE_ROLE_INVALID' USING ERRCODE = '23514';
    END IF;

    UPDATE access_account
    SET role = 'ADMINISTRATEUR', version = version + 1,
        updated_at = greatest(updated_at, statement_timestamp())
    WHERE id = candidate.id;
    INSERT INTO access_account_audit (actor_id, account_id, action, occurred_at, result, correlation_id)
    VALUES (candidate.id, candidate.id, 'BOOTSTRAP_FIRST_ADMINISTRATOR', statement_timestamp(), 'SUCCESS', request_id);

    RETURN 'INITIALIZED';
END;
$bootstrap$;

REVOKE EXECUTE ON FUNCTION bootstrap_first_administrator(text, text, uuid) FROM PUBLIC;
