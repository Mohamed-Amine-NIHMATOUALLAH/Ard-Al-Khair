CREATE TABLE crop_recommendation (
    id uuid PRIMARY KEY,
    parcel_id uuid NOT NULL REFERENCES parcel (id) ON DELETE CASCADE,
    owner_subject varchar(255) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    parameters jsonb NOT NULL,
    result jsonb NOT NULL
);

CREATE INDEX crop_recommendation_parcel_history
    ON crop_recommendation (parcel_id, owner_subject, created_at DESC, id DESC);
