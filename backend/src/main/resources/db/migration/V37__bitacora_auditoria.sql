-- V37: bitácora de auditoría inmutable (HU-50).
-- Cada registro se enlaza con el anterior de su cadena (una por empresa y otra para la plataforma)
-- mediante SHA-256. La base de datos rechaza cualquier cambio o borrado de la bitácora.

CREATE TABLE bitacora_auditoria (
    id_registro BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT,
    usuario VARCHAR(150),
    fecha TIMESTAMP WITH TIME ZONE NOT NULL,
    ip VARCHAR(45) NOT NULL,
    agente VARCHAR(255),
    metodo VARCHAR(10) NOT NULL,
    ruta VARCHAR(255) NOT NULL,
    operacion VARCHAR(40) NOT NULL,
    accion VARCHAR(150),
    entidad VARCHAR(80),
    id_entidad VARCHAR(80),
    resultado INTEGER NOT NULL,
    datos TEXT,
    hash_anterior VARCHAR(64) NOT NULL,
    hash VARCHAR(64) NOT NULL,
    CONSTRAINT uq_bitacora_auditoria_hash UNIQUE (hash)
);

CREATE INDEX idx_bitacora_empresa_registro ON bitacora_auditoria (id_empresa, id_registro);
CREATE INDEX idx_bitacora_fecha ON bitacora_auditoria (fecha);
CREATE INDEX idx_bitacora_usuario ON bitacora_auditoria (usuario);

-- Cabeza de cada cadena: se bloquea al registrar para que no haya dos registros con el mismo anterior.
CREATE TABLE bitacora_cadena (
    clave VARCHAR(40) PRIMARY KEY,
    ultimo_hash VARCHAR(64) NOT NULL,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE OR REPLACE FUNCTION fn_bitacora_inmutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'La bitácora de auditoría es inmutable: no se permite % sobre bitacora_auditoria', TG_OP
        USING ERRCODE = 'insufficient_privilege';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_bitacora_sin_cambios
    BEFORE UPDATE OR DELETE ON bitacora_auditoria
    FOR EACH ROW EXECUTE FUNCTION fn_bitacora_inmutable();

CREATE TRIGGER trg_bitacora_sin_truncate
    BEFORE TRUNCATE ON bitacora_auditoria
    FOR EACH STATEMENT EXECUTE FUNCTION fn_bitacora_inmutable();
