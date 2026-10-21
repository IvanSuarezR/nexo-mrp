-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V12: PERMISOS PARA MOTOR MRP Y REPORTES (HU-19, HU-20, HU-38, HU-40)
-- =============================================================================

INSERT INTO permiso (modulo, accion) VALUES
('MRP', 'CONSULTAR'),
('MRP', 'EJECUTAR'),
('REPORTES', 'CONSULTAR'),
('REPORTES', 'EXPORTAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- Asignar permisos al rol PLANIFICADOR
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'PLANIFICADOR'
  AND p.modulo IN ('MRP', 'REPORTES')
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp 
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

-- Asignar permisos al rol ADMINISTRADOR
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.modulo IN ('MRP', 'REPORTES')
  AND NOT EXISTS (
    SELECT 1 FROM rol_permiso rp 
    WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
