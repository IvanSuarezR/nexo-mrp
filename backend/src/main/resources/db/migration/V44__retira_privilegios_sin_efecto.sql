-- Privilegios que ningún endpoint exige: marcarlos en un rol no daba ni quitaba nada.
-- Usuarios, roles, bitácora y respaldos son del Admin (hasRole), no de un permiso delegable.
DELETE FROM permiso
 WHERE (modulo, accion) IN (
    ('SEGURIDAD', 'CONSULTAR'), ('SEGURIDAD', 'CREAR'), ('SEGURIDAD', 'EDITAR'), ('SEGURIDAD', 'DESACTIVAR'),
    ('USUARIOS', 'LEER'), ('USUARIOS', 'CREAR'), ('USUARIOS', 'EDITAR'), ('USUARIOS', 'ELIMINAR'),
    ('USUARIOS', 'CONSULTAR'), ('USUARIOS', 'DESACTIVAR'),
    ('PARAMETROS', 'LEER'), ('PARAMETROS', 'EDITAR'), ('PARAMETROS', 'CONSULTAR'),
    ('ARTICULOS', 'LEER'), ('ARTICULOS', 'ELIMINAR'),
    ('BOM', 'LEER'),
    ('INVENTARIO', 'EDITAR'), ('INVENTARIO', 'DESACTIVAR'), ('INVENTARIO', 'LEER'), ('INVENTARIO', 'MOVIMIENTOS'),
    ('REPORTES', 'LEER'),
    ('SUSCRIPCION', 'LEER'), ('SUSCRIPCION', 'CONSULTAR')
 );
