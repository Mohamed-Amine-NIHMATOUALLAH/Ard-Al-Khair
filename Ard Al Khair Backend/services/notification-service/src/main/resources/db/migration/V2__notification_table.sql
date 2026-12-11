CREATE TABLE notification (
    id                   uuid         PRIMARY KEY,
    destinataire_id      uuid         NOT NULL,
    type_notification    varchar(24)  NOT NULL
        CHECK (type_notification IN ('DIAGNOSTIC','IRRIGATION','METEO','CAPTEUR','INTERVENTION')),
    priorite             varchar(16)  NOT NULL
        CHECK (priorite IN ('INFO','AVERTISSEMENT','CRITIQUE')),
    statut               varchar(16)  NOT NULL DEFAULT 'NON_LUE'
        CHECK (statut IN ('NON_LUE','LUE','ARCHIVEE')),
    canal                varchar(16)  NOT NULL DEFAULT 'APPLICATION'
        CHECK (canal IN ('APPLICATION','EMAIL','SMS','MOBILE')),
    titre_key            varchar(120) NOT NULL CHECK (length(trim(titre_key)) > 0),
    message_key          varchar(120) NOT NULL CHECK (length(trim(message_key)) > 0),
    parametres_json      jsonb,
    source_evenement_id  uuid         NOT NULL,
    source_service       varchar(64)  NOT NULL CHECK (length(trim(source_service)) > 0),
    reference_objet      varchar(80),
    date_creation        timestamptz  NOT NULL,
    date_lecture         timestamptz,
    version              bigint       NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT uq_notification_source_dest UNIQUE (source_evenement_id, destinataire_id)
);

CREATE INDEX idx_notification_dest_statut   ON notification (destinataire_id, statut);
CREATE INDEX idx_notification_dest_creation ON notification (destinataire_id, date_creation DESC);
