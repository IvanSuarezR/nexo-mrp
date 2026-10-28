-- Reemplaza los tokens de enlace por un codigo OTP de 6 digitos (una fila por usuario).
DROP TABLE password_recovery_token;

CREATE TABLE password_recovery_token (
    id_usuario BIGINT PRIMARY KEY REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    codigo_hash VARCHAR(64) NOT NULL,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL,
    consumido_en TIMESTAMP WITH TIME ZONE,
    intentos INTEGER NOT NULL DEFAULT 0,
    ultimo_envio_en TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_password_recovery_expira ON password_recovery_token(expira_en);
