-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V13: CONFIGURACIÓN DE PERIODOS POQ (HU-20)
-- =============================================================================

ALTER TABLE parametro_planificacion 
ADD COLUMN periodos_poq INT NOT NULL DEFAULT 2 CHECK (periodos_poq > 0);
