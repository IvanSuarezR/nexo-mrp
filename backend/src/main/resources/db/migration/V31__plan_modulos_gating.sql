-- =============================================================================
-- V31: MÓDULOS HABILITADOS POR PLAN (GATING CUALITATIVO)
-- =============================================================================

CREATE TABLE IF NOT EXISTS plan_modulo (
    id_plan BIGINT NOT NULL,
    modulo VARCHAR(50) NOT NULL,
    PRIMARY KEY (id_plan, modulo),
    CONSTRAINT fk_plan_modulo_plan FOREIGN KEY (id_plan)
        REFERENCES plan_suscripcion(id_plan) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_plan_modulo_plan ON plan_modulo(id_plan);

-- 1. Plan GRATIS (Trial 14 días): Solo catálogo e inventario
INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'CATALOGO' FROM plan_suscripcion WHERE UPPER(nombre) = 'GRATIS'
ON CONFLICT DO NOTHING;

INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'INVENTARIOS' FROM plan_suscripcion WHERE UPPER(nombre) = 'GRATIS'
ON CONFLICT DO NOTHING;

-- 2. Plan BASICO: Catálogo, inventario y gestión básica de BOM
INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'CATALOGO' FROM plan_suscripcion WHERE UPPER(nombre) = 'BASICO'
ON CONFLICT DO NOTHING;

INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'INVENTARIOS' FROM plan_suscripcion WHERE UPPER(nombre) = 'BASICO'
ON CONFLICT DO NOTHING;

INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, 'PRODUCCION_BASICA' FROM plan_suscripcion WHERE UPPER(nombre) = 'BASICO'
ON CONFLICT DO NOTHING;

-- 3. Plan INTERMEDIO: Todo lo anterior + Demanda + MPS + Motor MRP + Proveedores + Reportes
INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, m.modulo
FROM plan_suscripcion p
CROSS JOIN (
    VALUES ('CATALOGO'), ('INVENTARIOS'), ('PRODUCCION_BASICA'),
           ('DEMANDA_PEDIDOS'), ('MPS'), ('MOTOR_MRP'), ('PROVEEDORES'), ('REPORTES')
) AS m(modulo)
WHERE UPPER(p.nombre) = 'INTERMEDIO'
ON CONFLICT DO NOTHING;

-- 4. Plan AVANZADO: Acceso total + Notificaciones + Reportes IA / Analítica
INSERT INTO plan_modulo (id_plan, modulo)
SELECT id_plan, m.modulo
FROM plan_suscripcion p
CROSS JOIN (
    VALUES ('CATALOGO'), ('INVENTARIOS'), ('PRODUCCION_BASICA'),
           ('DEMANDA_PEDIDOS'), ('MPS'), ('MOTOR_MRP'), ('PROVEEDORES'),
           ('REPORTES'), ('NOTIFICACIONES'), ('REPORTES_IA')
) AS m(modulo)
WHERE UPPER(p.nombre) = 'AVANZADO'
ON CONFLICT DO NOTHING;
