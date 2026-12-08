CREATE TABLE agricultural_plot (
    id uuid PRIMARY KEY,
    farm_id uuid NOT NULL,
    code varchar(64) NOT NULL CHECK (btrim(code) <> ''),
    hectares numeric NOT NULL CHECK (hectares > 0),
    UNIQUE (farm_id, code)
);

CREATE TABLE soil_analysis (
    plot_id uuid NOT NULL REFERENCES agricultural_plot(id),
    revision bigint NOT NULL CHECK (revision > 0),
    recorded_at timestamptz NOT NULL DEFAULT current_timestamp,
    texture varchar(32) NOT NULL CHECK (texture IN ('UNKNOWN','SAND','SILT','CLAY','LOAM','SANDY_LOAM','CLAY_LOAM','SILTY_CLAY_LOAM')),
    drainage varchar(16) NOT NULL CHECK (drainage IN ('UNKNOWN','POOR','MODERATE','GOOD')),
    origin varchar(16) NOT NULL CHECK (origin IN ('USER','LAB','ESTIMATE')),
    measured_on date, method varchar(160),
    sand numeric CHECK (sand BETWEEN 0 AND 100), silt numeric CHECK (silt BETWEEN 0 AND 100),
    clay numeric CHECK (clay BETWEEN 0 AND 100), ph numeric CHECK (ph BETWEEN 0 AND 14),
    depth_cm numeric CHECK (depth_cm > 0), organic_pct numeric CHECK (organic_pct BETWEEN 0 AND 100),
    ec_ds_m numeric CHECK (ec_ds_m >= 0), capacity_pct numeric CHECK (capacity_pct BETWEEN 0 AND 100),
    wilting_pct numeric CHECK (wilting_pct BETWEEN 0 AND 100), density_g_cm3 numeric CHECK (density_g_cm3 > 0),
    CHECK (coalesce(sand,0)+coalesce(silt,0)+coalesce(clay,0) <= 100.01),
    CHECK (sand+silt+clay >= 99.99),
    CHECK (wilting_pct <= capacity_pct),
    PRIMARY KEY (plot_id,revision)
);