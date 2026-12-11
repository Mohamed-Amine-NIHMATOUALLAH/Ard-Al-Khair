ALTER TABLE irrigation_plan
    DROP CONSTRAINT irrigation_plan_status_check;

ALTER TABLE irrigation_plan
    ADD CONSTRAINT irrigation_plan_status_check
    CHECK (status IN ('PROPOSED', 'CONFIRMED', 'REJECTED', 'CANCELLED', 'SUPERSEDED'));
