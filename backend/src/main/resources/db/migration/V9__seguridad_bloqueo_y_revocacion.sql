ALTER TABLE usuario
    ADD COLUMN intentos_fallidos INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN bloqueado_hasta TIMESTAMP WITH TIME ZONE;

CREATE TABLE token_revocado (
    jti VARCHAR(64) PRIMARY KEY,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_token_revocado_expira_en ON token_revocado(expira_en);
