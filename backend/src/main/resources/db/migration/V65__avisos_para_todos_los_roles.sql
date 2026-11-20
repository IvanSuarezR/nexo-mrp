-- HU-46: los avisos del teléfono y las alertas llegan a todos los roles base, no solo a Administrador y Planificador
-- (V11 se los dio solo a esos dos). Qué aviso recibe cada uno lo decide el permiso del tema: el stock bajo, quien ve
-- el inventario; el resumen de la corrida MRP, quien ve el MRP; las compras por aprobar, quien las aprueba.
-- Es V65 y no V62 (el número reservado de HU-46): en producción ya está aplicada V63, y una versión menor no entraría.
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
JOIN permiso p ON p.modulo = 'NOTIFICACIONES' AND p.accion IN ('CONSULTAR', 'EDITAR')
WHERE r.nombre IN ('ALMACENERO', 'COMPRADOR', 'JEFE_PRODUCCION')
  AND NOT EXISTS (
      SELECT 1 FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
