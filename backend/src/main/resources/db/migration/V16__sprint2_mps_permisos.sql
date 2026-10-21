-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V16: PERMISOS DEL PLAN MAESTRO DE PRODUCCIÓN (HU-17)
-- =============================================================================
-- La tabla plan_maestro_produccion ya la crea V14__sprint2_5_saas.sql (esquema autoritativo de
-- db2.5.txt); esta migración solo siembra los permisos del módulo MPS.

INSERT INTO permiso (modulo, accion) VALUES
('MPS', 'CONSULTAR'),
('MPS', 'CREAR'),
('MPS', 'EDITAR'),
('MPS', 'ELIMINAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- ADMINISTRADOR: todos los permisos del módulo MPS
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.modulo = 'MPS'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- JEFE_PRODUCCION: elabora y aprueba el Plan Maestro (HU-17)
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'JEFE_PRODUCCION'
  AND p.modulo = 'MPS'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- PLANIFICADOR: consulta el MPS (insumo del cálculo MRP)
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'PLANIFICADOR'
  AND p.modulo = 'MPS'
  AND p.accion = 'CONSULTAR'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
