CREATE TABLE parcel (
    id UUID PRIMARY KEY,
    owner_subject VARCHAR(255) NOT NULL,
    name VARCHAR(120) NOT NULL,
    area_hectares NUMERIC(12, 4) NOT NULL CHECK (area_hectares > 0),
    location_name VARCHAR(160) NOT NULL,
    latitude NUMERIC(9, 6),
    longitude NUMERIC(9, 6),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT parcel_coordinates_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT parcel_latitude_range CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT parcel_longitude_range CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180)
);

CREATE INDEX parcel_owner_created_idx ON parcel (owner_subject, created_at DESC);
