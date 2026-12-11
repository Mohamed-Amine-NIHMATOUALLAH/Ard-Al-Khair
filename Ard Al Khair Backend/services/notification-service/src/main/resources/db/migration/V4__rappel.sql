CREATE TABLE rappel (
    id               uuid        PRIMARY KEY,
    notification_id  uuid        NOT NULL REFERENCES notification(id),
    destinataire_id  uuid        NOT NULL,
    intervention_id  uuid        NOT NULL,
    declencher_a     timestamptz NOT NULL,
    statut           varchar(16) NOT NULL DEFAULT 'PENDING'
        CHECK (statut IN ('PENDING','PROCESSING','ENVOYE','ANNULE','EXPIRE')),
    cree_le          timestamptz NOT NULL,
    version          bigint      NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE INDEX idx_rappel_planificateur ON rappel (statut, declencher_a)
    WHERE statut = 'PENDING';
CREATE INDEX idx_rappel_intervention  ON rappel (intervention_id);
