-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V14: BASE MULTI-TENANT, ÍNDICE DE PROVEEDOR Y PERMISOS DE COMPRAS
-- =============================================================================

CREATE TABLE IF NOT EXISTS empresa (
    id_empresa BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_empresa VARCHAR(50) NOT NULL UNIQUE,
    razon_social VARCHAR(150) NOT NULL,
    dominio_slug VARCHAR(50) NOT NULL UNIQUE,
    tipo_rubro VARCHAR(50) NOT NULL DEFAULT 'MANUFACTURA',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO empresa (codigo_empresa, razon_social, dominio_slug, tipo_rubro)
VALUES ('DEFAULT', 'Empresa Principal Demo', 'demo', 'MANUFACTURA')
ON CONFLICT (codigo_empresa) DO NOTHING;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'parametro_sistema' AND column_name = 'id_empresa') THEN
        ALTER TABLE parametro_sistema ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'calendario_fabrica' AND column_name = 'id_empresa') THEN
        ALTER TABLE calendario_fabrica ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'usuario' AND column_name = 'id_empresa') THEN
        ALTER TABLE usuario ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'rol' AND column_name = 'id_empresa') THEN
        ALTER TABLE rol ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'unidad_medida' AND column_name = 'id_empresa') THEN
        ALTER TABLE unidad_medida ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'articulo' AND column_name = 'id_empresa') THEN
        ALTER TABLE articulo ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'parametro_planificacion' AND column_name = 'id_empresa') THEN
        ALTER TABLE parametro_planificacion ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'bom' AND column_name = 'id_empresa') THEN
        ALTER TABLE bom ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'bom_detalle' AND column_name = 'id_empresa') THEN
        ALTER TABLE bom_detalle ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'almacen' AND column_name = 'id_empresa') THEN
        ALTER TABLE almacen ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'ubicacion' AND column_name = 'id_empresa') THEN
        ALTER TABLE ubicacion ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'stock' AND column_name = 'id_empresa') THEN
        ALTER TABLE stock ADD COLUMN id_empresa BIGINT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'movimiento_inventario' AND column_name = 'id_empresa') THEN
        ALTER TABLE movimiento_inventario ADD COLUMN id_empresa BIGINT;
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'parametro_sistema' AND constraint_name = 'fk_parametro_sistema_empresa') THEN
        ALTER TABLE parametro_sistema ADD CONSTRAINT fk_parametro_sistema_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'calendario_fabrica' AND constraint_name = 'fk_calendario_fabrica_empresa') THEN
        ALTER TABLE calendario_fabrica ADD CONSTRAINT fk_calendario_fabrica_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'usuario' AND constraint_name = 'fk_usuario_empresa') THEN
        ALTER TABLE usuario ADD CONSTRAINT fk_usuario_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'rol' AND constraint_name = 'fk_rol_empresa') THEN
        ALTER TABLE rol ADD CONSTRAINT fk_rol_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'unidad_medida' AND constraint_name = 'fk_unidad_medida_empresa') THEN
        ALTER TABLE unidad_medida ADD CONSTRAINT fk_unidad_medida_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'articulo' AND constraint_name = 'fk_articulo_empresa') THEN
        ALTER TABLE articulo ADD CONSTRAINT fk_articulo_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'parametro_planificacion' AND constraint_name = 'fk_parametro_planificacion_empresa') THEN
        ALTER TABLE parametro_planificacion ADD CONSTRAINT fk_parametro_planificacion_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'bom' AND constraint_name = 'fk_bom_empresa') THEN
        ALTER TABLE bom ADD CONSTRAINT fk_bom_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'bom_detalle' AND constraint_name = 'fk_bom_detalle_empresa') THEN
        ALTER TABLE bom_detalle ADD CONSTRAINT fk_bom_detalle_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'almacen' AND constraint_name = 'fk_almacen_empresa') THEN
        ALTER TABLE almacen ADD CONSTRAINT fk_almacen_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'ubicacion' AND constraint_name = 'fk_ubicacion_empresa') THEN
        ALTER TABLE ubicacion ADD CONSTRAINT fk_ubicacion_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'stock' AND constraint_name = 'fk_stock_empresa') THEN
        ALTER TABLE stock ADD CONSTRAINT fk_stock_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE table_name = 'movimiento_inventario' AND constraint_name = 'fk_movimiento_inventario_empresa') THEN
        ALTER TABLE movimiento_inventario ADD CONSTRAINT fk_movimiento_inventario_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
    END IF;
END $$;

UPDATE parametro_sistema SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE calendario_fabrica SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE usuario SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL AND tipo_usuario IS NOT NULL;
UPDATE rol SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE unidad_medida SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE articulo SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE parametro_planificacion SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE bom SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE bom_detalle SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE almacen SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE ubicacion SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE stock SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;
UPDATE movimiento_inventario SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE id_empresa IS NULL;

ALTER TABLE parametro_sistema ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE calendario_fabrica ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE articulo ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE parametro_planificacion ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE bom ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE bom_detalle ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE almacen ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE ubicacion ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE stock ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE movimiento_inventario ALTER COLUMN id_empresa SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_articulo_proveedor_predeterminado
    ON articulo_proveedor (id_articulo)
    WHERE es_predeterminado;

INSERT INTO permiso (modulo, accion)
VALUES ('COMPRAS', 'CONSULTAR'),
       ('COMPRAS', 'CREAR'),
       ('COMPRAS', 'ACTUALIZAR'),
       ('COMPRAS', 'ELIMINAR')
ON CONFLICT (modulo, accion) DO NOTHING;

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
JOIN permiso p ON p.modulo = 'COMPRAS'
WHERE r.nombre = 'ADMINISTRADOR'
  AND NOT EXISTS (
      SELECT 1
      FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol
        AND rp.id_permiso = p.id_permiso
  );

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
JOIN permiso p ON p.modulo = 'COMPRAS'
WHERE r.nombre = 'COMPRADOR'
  AND NOT EXISTS (
      SELECT 1
      FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol
        AND rp.id_permiso = p.id_permiso
  );
