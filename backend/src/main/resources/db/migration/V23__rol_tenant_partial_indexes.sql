-- =============================================================================
-- V23: UNICIDAD DE ROLES POR TENANT — ÍNDICES PARCIALES
-- =============================================================================
-- Sustituye el constraint UNIQUE NULLS NOT DISTINCT de V11 (exclusivo de
-- PostgreSQL 15+) por dos índices parciales compatibles con PostgreSQL 8.0+
-- y con H2 (usado en los tests con perfil 'test').
--
-- Comportamiento resultante:
--   - Roles de sistema (id_empresa IS NULL): nombre único globalmente.
--   - Roles personalizados (id_empresa IS NOT NULL): nombre único por empresa.
-- =============================================================================

ALTER TABLE rol DROP CONSTRAINT IF EXISTS uq_rol_empresa_nombre;

-- Unicidad de nombre para roles globales del sistema (id_empresa = NULL)
CREATE UNIQUE INDEX IF NOT EXISTS uq_rol_sistema_nombre
    ON rol (nombre)
    WHERE id_empresa IS NULL;

-- Unicidad de (empresa, nombre) para roles personalizados de un tenant
CREATE UNIQUE INDEX IF NOT EXISTS uq_rol_empresa_nombre_custom
    ON rol (id_empresa, nombre)
    WHERE id_empresa IS NOT NULL;
