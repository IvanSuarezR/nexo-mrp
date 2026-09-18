-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V6: LEAST-PRIVILEGE EN PERMISOS DE ROLES
-- Revoca INVENTARIO_CREAR de PLANIFICADOR y COMPRADOR (solo consultan stock).
-- =============================================================================

DELETE FROM rol_permiso
 WHERE id_rol IN (SELECT id_rol FROM rol WHERE nombre IN ('PLANIFICADOR', 'COMPRADOR'))
   AND id_permiso IN (SELECT id_permiso FROM permiso WHERE modulo = 'INVENTARIO' AND accion = 'CREAR');
