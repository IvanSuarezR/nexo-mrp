-- Planes con capacidad acorde a cada tipo de empresa. Todos incluyen catálogo, BOM, inventario,
-- alertas y respaldos; cada nivel agrega módulos. NULL en un límite significa ilimitado.
UPDATE plan_suscripcion
   SET max_usuarios = 5, max_almacenes = 2, max_articulos = 300,
       backups_automaticos = FALSE, reportes_voz_ia = FALSE,
       precio_mensual = 0.00, precio_anual = 0.00
 WHERE UPPER(nombre) = 'GRATIS';

UPDATE plan_suscripcion
   SET max_usuarios = 15, max_almacenes = 5, max_articulos = 2000,
       backups_automaticos = TRUE, reportes_voz_ia = FALSE,
       precio_mensual = 19.00, precio_anual = 182.40
 WHERE UPPER(nombre) = 'BASICO';

UPDATE plan_suscripcion
   SET max_usuarios = 40, max_almacenes = 15, max_articulos = 10000,
       backups_automaticos = TRUE, reportes_voz_ia = FALSE,
       precio_mensual = 49.00, precio_anual = 470.40
 WHERE UPPER(nombre) = 'INTERMEDIO';

UPDATE plan_suscripcion
   SET max_usuarios = NULL, max_almacenes = 50, max_articulos = NULL,
       backups_automaticos = TRUE, reportes_voz_ia = TRUE,
       precio_mensual = 99.00, precio_anual = 950.40
 WHERE UPPER(nombre) = 'AVANZADO';

-- Los módulos de cada plan se reemplazan completos.
DELETE FROM plan_modulo
 WHERE id_plan IN (SELECT id_plan FROM plan_suscripcion
                    WHERE UPPER(nombre) IN ('GRATIS', 'BASICO', 'INTERMEDIO', 'AVANZADO'));

INSERT INTO plan_modulo (id_plan, modulo)
SELECT p.id_plan, m.modulo
  FROM plan_suscripcion p
 CROSS JOIN (VALUES ('CATALOGO'), ('PRODUCCION_BASICA'), ('INVENTARIOS'), ('NOTIFICACIONES'), ('RESPALDOS'))
       AS m(modulo)
 WHERE UPPER(p.nombre) IN ('GRATIS', 'BASICO', 'INTERMEDIO', 'AVANZADO');

INSERT INTO plan_modulo (id_plan, modulo)
SELECT p.id_plan, m.modulo
  FROM plan_suscripcion p
 CROSS JOIN (VALUES ('DEMANDA_PEDIDOS'), ('PROVEEDORES')) AS m(modulo)
 WHERE UPPER(p.nombre) IN ('BASICO', 'INTERMEDIO', 'AVANZADO');

INSERT INTO plan_modulo (id_plan, modulo)
SELECT p.id_plan, m.modulo
  FROM plan_suscripcion p
 CROSS JOIN (VALUES ('MPS'), ('MOTOR_MRP'), ('REPORTES')) AS m(modulo)
 WHERE UPPER(p.nombre) IN ('INTERMEDIO', 'AVANZADO');

INSERT INTO plan_modulo (id_plan, modulo)
SELECT p.id_plan, 'REPORTES_IA'
  FROM plan_suscripcion p
 WHERE UPPER(p.nombre) = 'AVANZADO';
