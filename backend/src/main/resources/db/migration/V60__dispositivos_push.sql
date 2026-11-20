-- V60 (HU-46, Pizarro): teléfonos que reciben avisos push con Firebase Cloud Messaging.
-- El token es único en toda la plataforma: si el teléfono inicia sesión con otra cuenta, la fila se reasigna.
-- No entra en los respaldos: es del teléfono, no un dato de la empresa.
CREATE TABLE dispositivo_push (
    id_dispositivo BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_usuario BIGINT NOT NULL REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    token VARCHAR(512) NOT NULL,
    plataforma VARCHAR(20) NOT NULL DEFAULT 'ANDROID' CHECK (plataforma IN ('ANDROID', 'IOS', 'WEB')),
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_dispositivo_push_token UNIQUE (token)
);

CREATE INDEX idx_dispositivo_push_usuario ON dispositivo_push(id_usuario);
