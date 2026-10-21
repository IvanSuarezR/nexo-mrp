-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V17: PERMISOS DE GESTIÓN DE PROVEEDORES (HU-25)
-- =============================================================================
-- Las tablas proveedor y articulo_proveedor ya las crea V14__sprint2_5_saas.sql
-- (esquema autoritativo de db2.5.txt); esta migración solo siembra los permisos del
-- módulo PROVEEDORES.
--
-- Nota: el identificador funcional del proveedor es la razón social
-- (uq_proveedor_empresa_razon de V14); no existe columna de código.

INSERT INTO permiso (modulo, accion) VALUES
('PROVEEDORES', 'CONSULTAR'),
('PROVEEDORES', 'CREAR'),
('PROVEEDORES', 'EDITAR'),
('PROVEEDORES', 'DESACTIVAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- ADMINISTRADOR: todos los permisos del módulo PROVEEDORES
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.modulo = 'PROVEEDORES'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- COMPRADOR: registra y mantiene el catálogo de proveedores (HU-25)
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'COMPRADOR'
  AND p.modulo = 'PROVEEDORES'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- JEFE_PRODUCCION, PLANIFICADOR y ALMACENERO: consulta del catálogo de proveedores
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre IN ('JEFE_PRODUCCION', 'PLANIFICADOR', 'ALMACENERO')
  AND p.modulo = 'PROVEEDORES'
  AND p.accion = 'CONSULTAR'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
