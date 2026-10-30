-- =============================================================================
-- V32: CUESTIONARIO DE ONBOARDING FABRIL Y PERFILAMIENTO SAAS
-- =============================================================================

CREATE TABLE IF NOT EXISTS cuestionario_onboarding (
    id_cuestionario BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL UNIQUE,
    rubro VARCHAR(100) NOT NULL,
    dias_laborales INT NOT NULL DEFAULT 5,
    turnos_trabajo INT NOT NULL DEFAULT 1,
    horizonte_semanas INT NOT NULL DEFAULT 12,
    tipo_manufactura VARCHAR(50) NOT NULL DEFAULT 'POR_LOTES',
    tamano_personal VARCHAR(50),
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cuestionario_empresa FOREIGN KEY (id_empresa)
        REFERENCES empresa(id_empresa) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cuestionario_empresa ON cuestionario_onboarding(id_empresa);
