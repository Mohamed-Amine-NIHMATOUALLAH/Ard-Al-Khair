CREATE TABLE access_account (
    id uuid PRIMARY KEY,
    issuer varchar(512) NOT NULL CHECK (length(trim(issuer)) > 0),
    keycloak_id varchar(255) NOT NULL CHECK (length(trim(keycloak_id)) > 0),
    role varchar(24) NOT NULL CHECK (role IN ('AGRICULTEUR', 'CONSEILLER_AGRICOLE', 'ADMINISTRATEUR')),
    statut varchar(16) NOT NULL CHECK (statut IN ('EN_ATTENTE', 'ACTIF', 'BLOQUE', 'DESACTIVE')),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL CHECK (updated_at >= created_at),
    version bigint NOT NULL CHECK (version >= 0),
    UNIQUE (issuer, keycloak_id)
);
