-- =============================================================================
-- SPRINT 2 - HU-16: PERMISOS DE PEDIDOS DE CLIENTES
-- El esquema de pedido_cliente y pedido_cliente_detalle ya lo crea
-- V14__sprint2_5_saas.sql (proveniente de db2.5.txt), por lo que esta migración
-- solo siembra los permisos del módulo PEDIDOS.
-- =============================================================================

INSERT INTO permiso (modulo, accion) VALUES
('PEDIDOS', 'CONSULTAR'),
('PEDIDOS', 'CREAR'),
('PEDIDOS', 'EDITAR'),
('PEDIDOS', 'CANCELAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- Asignar permisos al rol PLANIFICADOR
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'PLANIFICADOR'
  AND p.modulo = 'PEDIDOS'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- Asignar permisos al rol ADMINISTRADOR
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.modulo = 'PEDIDOS'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- Asignar permisos al rol JEFE_PRODUCCION (rol dueño de la vista de pedidos)
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'JEFE_PRODUCCION'
  AND p.modulo = 'PEDIDOS'
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
