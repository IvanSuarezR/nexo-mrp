ALTER TABLE usuario
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;

CREATE TABLE password_recovery_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    id_usuario BIGINT NOT NULL REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL,
    consumido_en TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_password_recovery_usuario_expira
    ON password_recovery_token(id_usuario, expira_en);
