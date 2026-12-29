-- V6: Ajout des caractéristiques agronomiques nécessaires pour le modèle d'irrigation TimesFM

-- Caractéristiques de la culture
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS crop_type VARCHAR(64);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS growth_stage VARCHAR(32);

-- Caractéristiques du sol
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS soil_type VARCHAR(32);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS field_capacity_m3_m3 NUMERIC(5,3);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS permanent_wilting_point_m3_m3 NUMERIC(5,3);

-- Caractéristiques racinaires
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS root_depth_m NUMERIC(4,2);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS depletion_fraction NUMERIC(3,2);

-- Coefficient cultural
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS crop_coefficient NUMERIC(3,2);

-- Système d'irrigation
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS irrigation_method VARCHAR(32);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS irrigation_efficiency NUMERIC(3,2);
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS flow_rate_m3_h NUMERIC(8,2);

-- Contraintes d'irrigation (JSON pour flexibilité)
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS irrigation_constraints JSONB;

-- Métadonnées de complétude
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS agronomic_data_complete BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE parcel ADD COLUMN IF NOT EXISTS agronomic_data_updated_at TIMESTAMPTZ;

-- Index pour recherche par type de culture
CREATE INDEX IF NOT EXISTS parcel_crop_type_idx ON parcel (crop_type) WHERE crop_type IS NOT NULL;

-- Contraintes (drop si existe pour recréer proprement)
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'parcel_agronomic_completeness') THEN
        ALTER TABLE parcel ADD CONSTRAINT parcel_agronomic_completeness CHECK (
            agronomic_data_complete = FALSE OR (
                crop_type IS NOT NULL AND
                soil_type IS NOT NULL AND
                field_capacity_m3_m3 IS NOT NULL AND
                permanent_wilting_point_m3_m3 IS NOT NULL AND
                root_depth_m IS NOT NULL AND
                depletion_fraction IS NOT NULL AND
                crop_coefficient IS NOT NULL AND
                irrigation_method IS NOT NULL AND
                irrigation_efficiency IS NOT NULL
            )
        );
    END IF;
END $$;

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'parcel_wilting_lt_capacity') THEN
        ALTER TABLE parcel ADD CONSTRAINT parcel_wilting_lt_capacity CHECK (
            permanent_wilting_point_m3_m3 IS NULL OR 
            field_capacity_m3_m3 IS NULL OR 
            permanent_wilting_point_m3_m3 < field_capacity_m3_m3
        );
    END IF;
END $$;

-- Commentaires (idempotent par nature)
COMMENT ON COLUMN parcel.crop_type IS 'Type de culture (wheat, tomato, olive, etc.)';
COMMENT ON COLUMN parcel.growth_stage IS 'Stade de croissance (initial, development, mid, late)';
COMMENT ON COLUMN parcel.soil_type IS 'Type de sol (sandy_loam, clay_loam, etc.)';
COMMENT ON COLUMN parcel.field_capacity_m3_m3 IS 'Capacité au champ en m3/m3 (humidité max retenue)';
COMMENT ON COLUMN parcel.permanent_wilting_point_m3_m3 IS 'Point de flétrissement permanent en m3/m3';
COMMENT ON COLUMN parcel.root_depth_m IS 'Profondeur racinaire effective en mètres';
COMMENT ON COLUMN parcel.depletion_fraction IS 'Fraction de déplétion admissible (0-1)';
COMMENT ON COLUMN parcel.crop_coefficient IS 'Coefficient cultural Kc';
COMMENT ON COLUMN parcel.irrigation_method IS 'Méthode irrigation (drip, sprinkler, surface)';
COMMENT ON COLUMN parcel.irrigation_efficiency IS 'Efficience du système irrigation (0-1)';
COMMENT ON COLUMN parcel.flow_rate_m3_h IS 'Débit disponible en m3/h';
COMMENT ON COLUMN parcel.irrigation_constraints IS 'Contraintes JSON: plages horaires, jours interdits, etc.';
COMMENT ON COLUMN parcel.agronomic_data_complete IS 'TRUE si toutes données agronomiques requises sont renseignées';
