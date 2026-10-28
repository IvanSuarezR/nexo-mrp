-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V19: SAAS FASE 2 (LÍMITES, PAGO Y NIT DE EMPRESA)
-- =============================================================================

-- 1. Agregar columna nit a tabla empresa y asegurar unicidad
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS nit VARCHAR(50);
CREATE UNIQUE INDEX IF NOT EXISTS uq_empresa_nit ON empresa(nit) WHERE nit IS NOT NULL;

-- Asignar NIT por defecto a la empresa principal demo si no lo tiene
UPDATE empresa SET nit = '1020304050' WHERE codigo_empresa = 'DEFAULT' AND nit IS NULL;

-- 2. Ajustar plan_suscripcion para soportar límites de artículos y almacenes
ALTER TABLE plan_suscripcion ALTER COLUMN max_usuarios DROP NOT NULL;
ALTER TABLE plan_suscripcion ADD COLUMN IF NOT EXISTS max_articulos INT NULL;
ALTER TABLE plan_suscripcion ADD COLUMN IF NOT EXISTS max_almacenes INT NULL;

-- 3. Ajustar suscripcion_empresa para almacenar método y monto pagado
ALTER TABLE suscripcion_empresa ADD COLUMN IF NOT EXISTS metodo_pago VARCHAR(50) NULL;
ALTER TABLE suscripcion_empresa ADD COLUMN IF NOT EXISTS monto_pagado NUMERIC(10, 2) NULL;

-- 4. Actualizar límites de los planes existentes según especificación
-- BASICO: 3 usuarios, 10 artículos, 1 almacén
UPDATE plan_suscripcion 
   SET max_usuarios = 3, max_articulos = 10, max_almacenes = 1 
 WHERE nombre = 'BASICO';

-- PROFESIONAL: 15 usuarios, 1000 artículos, 5 almacenes
UPDATE plan_suscripcion 
   SET max_usuarios = 15, max_articulos = 1000, max_almacenes = 5 
 WHERE nombre = 'PROFESIONAL';

-- ENTERPRISE: todo NULL (ilimitado)
UPDATE plan_suscripcion 
   SET max_usuarios = NULL, max_articulos = NULL, max_almacenes = NULL 
 WHERE nombre = 'ENTERPRISE';

-- 5. Asegurar suscripción ACTIVA en ENTERPRISE para la empresa 1 (DEFAULT)
INSERT INTO suscripcion_empresa (id_empresa, id_plan, fecha_inicio, fecha_fin, estado, metodo_pago, monto_pagado)
SELECT e.id_empresa, p.id_plan, CURRENT_DATE, CURRENT_DATE + INTERVAL '10 years', 'ACTIVA', 'SISTEMA', 0.00
  FROM empresa e, plan_suscripcion p
 WHERE e.codigo_empresa = 'DEFAULT'
   AND p.nombre = 'ENTERPRISE'
   AND NOT EXISTS (SELECT 1 FROM suscripcion_empresa s WHERE s.id_empresa = e.id_empresa);

-- Si la empresa 1 ya tenía suscripción en otro plan, asegurar que esté activa y sin vencimiento próximo
UPDATE suscripcion_empresa
   SET estado = 'ACTIVA',
       fecha_fin = CURRENT_DATE + INTERVAL '10 years'
 WHERE id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
