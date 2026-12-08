CREATE TABLE sensor_device (
    id UUID PRIMARY KEY,
    owner_subject VARCHAR(255) NOT NULL,
    parcel_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    sensor_type VARCHAR(40) NOT NULL,
    unit VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX sensor_owner_idx ON sensor_device (owner_subject, created_at DESC);
CREATE INDEX sensor_parcel_idx ON sensor_device (parcel_id);

CREATE TABLE sensor_measurement (
    id UUID PRIMARY KEY,
    sensor_id UUID NOT NULL REFERENCES sensor_device(id) ON DELETE CASCADE,
    value NUMERIC(16, 6) NOT NULL,
    measured_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX measurement_sensor_time_idx ON sensor_measurement (sensor_id, measured_at DESC);
