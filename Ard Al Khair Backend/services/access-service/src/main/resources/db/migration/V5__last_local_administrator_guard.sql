CREATE TABLE access_administrator_guard (
    singleton boolean PRIMARY KEY CHECK (singleton),
    revision bigint NOT NULL
);

INSERT INTO access_administrator_guard VALUES (true, 0);

CREATE FUNCTION protect_last_local_administrator()
RETURNS trigger
LANGUAGE plpgsql
AS $guard$
DECLARE
    was_admin boolean := false;
    will_be_admin boolean := false;
BEGIN
    IF TG_OP <> 'INSERT' THEN
        was_admin := OLD.role = 'ADMINISTRATEUR' AND OLD.statut = 'ACTIF';
    END IF;

    IF TG_OP <> 'DELETE' THEN
        will_be_admin := NEW.role = 'ADMINISTRATEUR' AND NEW.statut = 'ACTIF';
    END IF;

    IF was_admin IS DISTINCT FROM will_be_admin THEN
        UPDATE access_administrator_guard SET revision = revision + 1 WHERE singleton;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'ADMINISTRATOR_GUARD_MISSING';
        END IF;

        IF was_admin AND NOT EXISTS (
            SELECT 1 FROM access_account
            WHERE role = 'ADMINISTRATEUR' AND statut = 'ACTIF' AND id <> OLD.id
        ) THEN
            RAISE EXCEPTION 'LAST_ACTIVE_ADMIN_PROTECTED' USING ERRCODE = '23514';
        END IF;
    END IF;

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$guard$;

CREATE TRIGGER access_account_administrator_guard
BEFORE INSERT OR UPDATE OF role, statut OR DELETE ON access_account
FOR EACH ROW EXECUTE FUNCTION protect_last_local_administrator();
