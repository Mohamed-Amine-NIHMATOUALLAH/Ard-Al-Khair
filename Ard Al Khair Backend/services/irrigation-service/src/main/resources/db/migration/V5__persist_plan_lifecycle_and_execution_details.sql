ALTER TABLE irrigation_plan
    DROP CONSTRAINT irrigation_plan_status_check;

ALTER TABLE irrigation_plan
    ADD CONSTRAINT irrigation_plan_status_check
    CHECK (status IN ('PROPOSED', 'CONFIRMED', 'POSTPONED', 'COMPLETED', 'REJECTED', 'CANCELLED', 'SUPERSEDED'));

ALTER TABLE irrigation_execution
    ALTER COLUMN net_dose_mm DROP NOT NULL,
    ALTER COLUMN gross_dose_mm DROP NOT NULL,
    ALTER COLUMN duration_minutes DROP NOT NULL,
    ALTER COLUMN method DROP NOT NULL;

CREATE UNIQUE INDEX irrigation_execution_plan_uq
    ON irrigation_execution (plan_id)
    WHERE plan_id IS NOT NULL;
