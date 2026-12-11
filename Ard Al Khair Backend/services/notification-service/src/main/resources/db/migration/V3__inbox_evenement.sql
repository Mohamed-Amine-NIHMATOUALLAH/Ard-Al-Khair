CREATE TABLE inbox_evenement (
    id                uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    cle_idempotence   varchar(220) NOT NULL UNIQUE,
    service_producteur varchar(64) NOT NULL,
    type_evenement    varchar(64)  NOT NULL,
    reference_objet   varchar(80),
    statut            varchar(20)  NOT NULL DEFAULT 'EN_TRAITEMENT'
        CHECK (statut IN ('EN_TRAITEMENT','TRAITE','ECHEC','DEAD')),
    tentatives        integer      NOT NULL DEFAULT 0 CHECK (tentatives >= 0),
    correlation_id    uuid         NOT NULL,
    cree_a            timestamptz  NOT NULL,
    mis_a_jour_a      timestamptz  NOT NULL,
    derniere_erreur   varchar(512)
);

CREATE INDEX idx_inbox_cle    ON inbox_evenement (cle_idempotence);
CREATE INDEX idx_inbox_statut ON inbox_evenement (statut, cree_a);
