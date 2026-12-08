CREATE TABLE file_token
(
    id              UUID        NOT NULL DEFAULT uuidv7(),
    token_hash      VARCHAR(64) NOT NULL UNIQUE,
    path            VARCHAR     NOT NULL,
    disposition     VARCHAR(15) NOT NULL CHECK (disposition in ('INLINE', 'ATTACHMENT')),
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IDX_file_token_expires_at ON file_token (expires_at);