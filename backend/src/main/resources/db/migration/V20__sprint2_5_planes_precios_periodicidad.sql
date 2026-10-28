-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V20: PLANES DEFINITIVOS, PRECIOS Y PERIODICIDAD
-- =============================================================================

-- 1. Agregar columna precio_anual a plan_suscripcion
ALTER TABLE plan_suscripcion ADD COLUMN IF NOT EXISTS precio_anual NUMERIC(10, 2) DEFAULT 0.00;

-- 2. Agregar columna periodicidad a suscripcion_empresa y permitir fecha_fin nula (permanente)
ALTER TABLE suscripcion_empresa ADD COLUMN IF NOT EXISTS periodicidad VARCHAR(20) DEFAULT 'MENSUAL' NOT NULL;
ALTER TABLE suscripcion_empresa ALTER COLUMN fecha_fin DROP NOT NULL;

-- 3. Renombrar planes antiguos para conservar integridad referencial en suscripciones
UPDATE plan_suscripcion SET nombre = 'INTERMEDIO' WHERE nombre = 'PROFESIONAL' AND NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'INTERMEDIO');
UPDATE plan_suscripcion SET nombre = 'AVANZADO' WHERE nombre = 'ENTERPRISE' AND NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'AVANZADO');

-- 4. Insertar plan GRATIS si no existe
INSERT INTO plan_suscripcion (nombre, max_usuarios, max_almacenes, max_articulos, backups_automaticos, reportes_voz_ia, precio_mensual, precio_anual)
SELECT 'GRATIS', 1, 1, 50, FALSE, FALSE, 0.00, 0.00
WHERE NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'GRATIS');

-- 5. Insertar plan BASICO si no existe
INSERT INTO plan_suscripcion (nombre, max_usuarios, max_almacenes, max_articulos, backups_automaticos, reportes_voz_ia, precio_mensual, precio_anual)
SELECT 'BASICO', 3, 2, 200, FALSE, FALSE, 9.00, 86.40
WHERE NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'BASICO');

-- 6. Insertar plan INTERMEDIO si no existe
INSERT INTO plan_suscripcion (nombre, max_usuarios, max_almacenes, max_articulos, backups_automaticos, reportes_voz_ia, precio_mensual, precio_anual)
SELECT 'INTERMEDIO', 8, 5, 1000, TRUE, FALSE, 19.00, 182.40
WHERE NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'INTERMEDIO');

-- 7. Insertar plan AVANZADO si no existe
INSERT INTO plan_suscripcion (nombre, max_usuarios, max_almacenes, max_articulos, backups_automaticos, reportes_voz_ia, precio_mensual, precio_anual)
SELECT 'AVANZADO', 20, 10, 5000, TRUE, TRUE, 35.00, 336.00
WHERE NOT EXISTS (SELECT 1 FROM plan_suscripcion WHERE nombre = 'AVANZADO');

-- 8. Actualizar valores exactos de los 4 planes definitivos
UPDATE plan_suscripcion
   SET precio_mensual = 0.00,
       precio_anual = 0.00,
       max_usuarios = 1,
       max_almacenes = 1,
       max_articulos = 50,
       backups_automaticos = FALSE,
       reportes_voz_ia = FALSE
 WHERE nombre = 'GRATIS';

UPDATE plan_suscripcion
   SET precio_mensual = 9.00,
       precio_anual = 86.40,
       max_usuarios = 3,
       max_almacenes = 2,
       max_articulos = 200,
       backups_automaticos = FALSE,
       reportes_voz_ia = FALSE
 WHERE nombre = 'BASICO';

UPDATE plan_suscripcion
   SET precio_mensual = 19.00,
       precio_anual = 182.40,
       max_usuarios = 8,
       max_almacenes = 5,
       max_articulos = 1000,
       backups_automaticos = TRUE,
       reportes_voz_ia = FALSE
 WHERE nombre = 'INTERMEDIO';

UPDATE plan_suscripcion
   SET precio_mensual = 35.00,
       precio_anual = 336.00,
       max_usuarios = 20,
       max_almacenes = 10,
       max_articulos = 5000,
       backups_automaticos = TRUE,
       reportes_voz_ia = TRUE
 WHERE nombre = 'AVANZADO';
