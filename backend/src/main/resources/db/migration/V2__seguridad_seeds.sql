-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V2: SEMILLAS DE SEGURIDAD, ROLES, PERMISOS Y ADMIN
-- =============================================================================

INSERT INTO rol (nombre) VALUES 
('ADMINISTRADOR'),
('PLANIFICADOR'),
('COMPRADOR'),
('ALMACENERO'),
('JEFE_PRODUCCION');

INSERT INTO permiso (modulo, accion) VALUES
('SEGURIDAD', 'CREAR'), ('SEGURIDAD', 'EDITAR'), ('SEGURIDAD', 'DESACTIVAR'), ('SEGURIDAD', 'CONSULTAR'),
('PARAMETROS_SISTEMA', 'CREAR'), ('PARAMETROS_SISTEMA', 'EDITAR'), ('PARAMETROS_SISTEMA', 'CONSULTAR'),
('ARTICULOS', 'CREAR'), ('ARTICULOS', 'EDITAR'), ('ARTICULOS', 'DESACTIVAR'), ('ARTICULOS', 'CONSULTAR'),
('BOM', 'CREAR'), ('BOM', 'EDITAR'), ('BOM', 'DESACTIVAR'), ('BOM', 'CONSULTAR'),
('ALMACENES', 'CREAR'), ('ALMACENES', 'EDITAR'), ('ALMACENES', 'DESACTIVAR'), ('ALMACENES', 'CONSULTAR'),
('INVENTARIO', 'CREAR'), ('INVENTARIO', 'EDITAR'), ('INVENTARIO', 'DESACTIVAR'), ('INVENTARIO', 'CONSULTAR');

-- ADMINISTRADOR: todos los permisos
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r, permiso p
 WHERE r.nombre = 'ADMINISTRADOR';

-- ASIGNACIÓN DE PERMISOS POR ROL
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r, permiso p
 WHERE (r.nombre = 'PLANIFICADOR' AND (p.accion = 'CONSULTAR' OR p.modulo IN ('ARTICULOS', 'BOM', 'INVENTARIO')))
    OR (r.nombre = 'COMPRADOR' AND (p.modulo = 'INVENTARIO' OR p.accion = 'CONSULTAR'))
    OR (r.nombre = 'ALMACENERO' AND (p.modulo IN ('ALMACENES', 'INVENTARIO') OR p.accion = 'CONSULTAR'))
    OR (r.nombre = 'JEFE_PRODUCCION' AND (p.accion = 'CONSULTAR' OR p.modulo IN ('ARTICULOS', 'BOM')));

-- USUARIO ADMINISTRADOR INICIAL (admin@nexo.local / Admin123!)
INSERT INTO usuario (nombre, apellido, email, password_hash, activo)
VALUES ('Administrador', 'Sistema', 'admin@nexo.local', '$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm', TRUE);

INSERT INTO usuario_rol (id_usuario, id_rol)
SELECT u.id_usuario, r.id_rol
  FROM usuario u, rol r
 WHERE u.email = 'admin@nexo.local'
   AND r.nombre = 'ADMINISTRADOR';
