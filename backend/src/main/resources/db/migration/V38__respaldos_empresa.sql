-- V38: respaldos y restauración por empresa (HU-53).
-- backup_empresa_registro existe desde V14 y no se usaba: se completa con lo necesario para listar,
-- verificar y restaurar cada respaldo.

ALTER TABLE backup_empresa_registro
    ADD COLUMN modulos VARCHAR(200) NOT NULL DEFAULT 'TODOS',
    ADD COLUMN tamano_bytes BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN registros INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN creado_por VARCHAR(150),
    ADD COLUMN estado VARCHAR(20) NOT NULL DEFAULT 'COMPLETADO';

ALTER TABLE backup_empresa_registro
    ADD CONSTRAINT ck_backup_estado CHECK (estado IN ('COMPLETADO', 'FALLIDO'));

CREATE INDEX IF NOT EXISTS idx_backup_empresa_fecha ON backup_empresa_registro (id_empresa, creado_en DESC);

-- Programación de respaldos automáticos de cada empresa (planes con backups_automaticos).
CREATE TABLE respaldo_programacion (
    id_empresa BIGINT PRIMARY KEY REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    activo BOOLEAN NOT NULL DEFAULT FALSE,
    frecuencia VARCHAR(10) NOT NULL DEFAULT 'DIARIA',
    hora SMALLINT NOT NULL DEFAULT 2,
    retener SMALLINT NOT NULL DEFAULT 7,
    ultimo_respaldo TIMESTAMP WITH TIME ZONE,
    actualizado_por VARCHAR(150),
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_respaldo_frecuencia CHECK (frecuencia IN ('DIARIA', 'SEMANAL')),
    CONSTRAINT ck_respaldo_hora CHECK (hora BETWEEN 0 AND 23),
    CONSTRAINT ck_respaldo_retener CHECK (retener BETWEEN 1 AND 60)
);

-- Respaldos manuales desde el plan BÁSICO; automáticos según plan_suscripcion.backups_automaticos.
INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'RESPALDOS' FROM plan_suscripcion WHERE UPPER(nombre) IN ('BASICO', 'INTERMEDIO', 'AVANZADO')
ON CONFLICT DO NOTHING;
