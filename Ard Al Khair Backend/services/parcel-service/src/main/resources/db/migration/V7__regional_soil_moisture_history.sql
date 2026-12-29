-- V7: Stockage de l'historique régional SMAP pour TimesFM (512 jours requis)

CREATE TABLE IF NOT EXISTS regional_soil_moisture_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Identification de la cellule SMAP
    cell_id VARCHAR(64) NOT NULL,
    latitude NUMERIC(9,6) NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude NUMERIC(9,6) NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    
    -- Timestamps (UTC obligatoire)
    observation_date TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    
    -- Données d'humidité du sol
    soil_moisture_rootzone_m3_m3 NUMERIC(5,3) NOT NULL CHECK (soil_moisture_rootzone_m3_m3 BETWEEN 0 AND 1),
    soil_moisture_surface_m3_m3 NUMERIC(5,3) CHECK (soil_moisture_surface_m3_m3 IS NULL OR (soil_moisture_surface_m3_m3 BETWEEN 0 AND 1)),
    
    -- Métadonnées de provenance
    unit VARCHAR(16) NOT NULL DEFAULT 'm3/m3',
    source VARCHAR(128) NOT NULL,
    measurement_scope VARCHAR(16) NOT NULL DEFAULT 'regional',
    quality VARCHAR(16) NOT NULL,
    provenance TEXT NOT NULL,
    granule_id VARCHAR(128),
    granule_ids JSONB,
    spatial_resolution_m NUMERIC NOT NULL CHECK (spatial_resolution_m > 0),
    
    -- Flags
    synthetic BOOLEAN NOT NULL DEFAULT FALSE,
    
    -- Audit
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Contraintes (gérées séparément pour idempotence)
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_unique_obs') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_unique_obs UNIQUE(cell_id, observation_date);
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_available_after_obs') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_available_after_obs CHECK (available_at >= observation_date);
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_valid_quality') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_valid_quality CHECK (quality IN ('qualified', 'flagged', 'rejected'));
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_valid_scope') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_valid_scope CHECK (measurement_scope = 'regional');
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_valid_unit') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_valid_unit CHECK (unit = 'm3/m3');
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'regional_smap_midnight_obs') THEN
        ALTER TABLE regional_soil_moisture_history ADD CONSTRAINT regional_smap_midnight_obs CHECK (
            EXTRACT(HOUR FROM observation_date AT TIME ZONE 'UTC') = 0 
            AND EXTRACT(MINUTE FROM observation_date) = 0
            AND EXTRACT(SECOND FROM observation_date) = 0
        );
    END IF;
END $$;

-- Index (idempotent)
CREATE INDEX IF NOT EXISTS regional_smap_cell_date_idx ON regional_soil_moisture_history(cell_id, observation_date DESC);
CREATE INDEX IF NOT EXISTS regional_smap_coords_idx ON regional_soil_moisture_history(latitude, longitude, observation_date DESC);
CREATE INDEX IF NOT EXISTS regional_smap_quality_idx ON regional_soil_moisture_history(quality) WHERE quality = 'qualified';
CREATE INDEX IF NOT EXISTS regional_smap_synthetic_idx ON regional_soil_moisture_history(synthetic) WHERE synthetic = TRUE;
CREATE INDEX IF NOT EXISTS regional_smap_source_idx ON regional_soil_moisture_history(source);

-- Vue matérialisée (drop + create pour idempotence)
DROP MATERIALIZED VIEW IF EXISTS regional_smap_coverage_stats;
CREATE MATERIALIZED VIEW regional_smap_coverage_stats AS
SELECT 
    cell_id,
    latitude,
    longitude,
    source,
    COUNT(*) as observation_count,
    MIN(observation_date) as earliest_observation,
    MAX(observation_date) as latest_observation,
    COUNT(*) FILTER (WHERE quality = 'qualified') as qualified_count,
    COUNT(*) FILTER (WHERE synthetic = TRUE) as synthetic_count,
    AVG(soil_moisture_rootzone_m3_m3) as avg_moisture,
    STDDEV(soil_moisture_rootzone_m3_m3) as stddev_moisture
FROM regional_soil_moisture_history
GROUP BY cell_id, latitude, longitude, source;

CREATE UNIQUE INDEX IF NOT EXISTS regional_smap_coverage_stats_idx ON regional_smap_coverage_stats(cell_id, source);

-- Commentaires (idempotent)
COMMENT ON TABLE regional_soil_moisture_history IS 'Historique régional SMAP pour le modèle TimesFM (512 jours requis)';
COMMENT ON COLUMN regional_soil_moisture_history.cell_id IS 'Identifiant de la cellule SMAP (~9km résolution)';
COMMENT ON COLUMN regional_soil_moisture_history.observation_date IS 'Date observation UTC à minuit (00:00:00)';
COMMENT ON COLUMN regional_soil_moisture_history.synthetic IS 'TRUE si données simulées (dev/test), FALSE si réelles';
COMMENT ON COLUMN regional_soil_moisture_history.quality IS 'qualified=utilisable, flagged=avertissement, rejected=inutilisable';
COMMENT ON COLUMN regional_soil_moisture_history.spatial_resolution_m IS 'Résolution spatiale en mètres (~9000 pour SMAP L4)';
