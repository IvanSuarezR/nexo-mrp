-- Apariencia elegida por cada persona (claro, oscuro, del sistema). NULL = la de la empresa.
ALTER TABLE usuario ADD COLUMN tema_preferido VARCHAR(10);
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_tema_preferido
    CHECK (tema_preferido IS NULL OR tema_preferido IN ('CLARO', 'OSCURO', 'SISTEMA'));

-- Permiso para que un rol propio (no solo el Admin) cambie la personalización de la empresa.
INSERT INTO permiso (modulo, accion)
SELECT 'PERSONALIZACION', 'EDITAR'
 WHERE NOT EXISTS (SELECT 1 FROM permiso WHERE modulo = 'PERSONALIZACION' AND accion = 'EDITAR');

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r, permiso p
 WHERE r.nombre = 'ADMINISTRADOR'
   AND p.modulo = 'PERSONALIZACION' AND p.accion = 'EDITAR'
   AND NOT EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso);
