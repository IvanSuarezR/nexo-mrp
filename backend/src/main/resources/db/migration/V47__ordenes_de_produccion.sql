-- V47 (Sprint 3, Ivan): órdenes de producción (HU-30, HU-31, HU-32) y origen de cada movimiento en el Kárdex.

-- 1. Cada movimiento dice quién lo originó y con qué documento (Sp3-08). Los anteriores quedan como manuales.
ALTER TABLE movimiento_inventario
    ADD COLUMN origen VARCHAR(30) NOT NULL DEFAULT 'MANUAL'
        CHECK (origen IN ('MANUAL', 'RECEPCION_COMPRA', 'PRODUCCION', 'INVENTARIO_FISICO')),
    ADD COLUMN referencia VARCHAR(60);

CREATE INDEX idx_movimiento_referencia ON movimiento_inventario(id_empresa, referencia) WHERE referencia IS NOT NULL;

-- 2. Órdenes de producción. id_orden_planificada e id_bom son referencias sin llave foránea: los respaldos
--    restauran el MRP y la BOM por separado, y una llave rompería esa restauración.
CREATE TABLE orden_produccion (
    id_orden_produccion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    codigo VARCHAR(30) NOT NULL,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo),
    cantidad_planificada NUMERIC(14,4) NOT NULL CHECK (cantidad_planificada > 0),
    cantidad_producida NUMERIC(14,4) NOT NULL DEFAULT 0 CHECK (cantidad_producida >= 0),
    estado VARCHAR(20) NOT NULL DEFAULT 'PLANIFICADA'
        CHECK (estado IN ('PLANIFICADA', 'LIBERADA', 'EN_PROCESO', 'CERRADA', 'ANULADA')),
    fecha_inicio DATE NOT NULL,
    fecha_entrega DATE NOT NULL,
    -- Sin almacén de componentes: se toman de cualquier almacén activo, primero del que tiene más stock.
    id_almacen_componentes BIGINT REFERENCES almacen(id_almacen),
    id_almacen_destino BIGINT NOT NULL REFERENCES almacen(id_almacen),
    id_bom BIGINT,
    id_orden_planificada BIGINT,
    observaciones VARCHAR(500),
    motivo_anulacion VARCHAR(500),
    creado_por VARCHAR(150),
    liberado_por VARCHAR(150),
    fecha_liberacion TIMESTAMP WITH TIME ZONE,
    cerrado_por VARCHAR(150),
    fecha_cierre TIMESTAMP WITH TIME ZONE,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_orden_produccion_codigo UNIQUE (id_empresa, codigo),
    CONSTRAINT ck_orden_produccion_fechas CHECK (fecha_entrega >= fecha_inicio)
);

CREATE INDEX idx_orden_produccion_estado ON orden_produccion(id_empresa, estado);
CREATE INDEX idx_orden_produccion_planificada ON orden_produccion(id_orden_planificada) WHERE id_orden_planificada IS NOT NULL;

-- 3. Permisos: consultar, crear (también desde el MRP), liberar y cerrar o anular.
INSERT INTO permiso (modulo, accion) VALUES
    ('PRODUCCION', 'CONSULTAR'), ('PRODUCCION', 'CREAR'), ('PRODUCCION', 'LIBERAR'), ('PRODUCCION', 'CERRAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- ADMINISTRADOR y JEFE_PRODUCCION: todo. PLANIFICADOR: consultar y crear. ALMACENERO: consultar (entrega los
-- componentes y recibe el terminado).
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r
  JOIN permiso p ON p.modulo = 'PRODUCCION'
 WHERE (r.nombre IN ('ADMINISTRADOR', 'JEFE_PRODUCCION')
        OR (r.nombre = 'PLANIFICADOR' AND p.accion IN ('CONSULTAR', 'CREAR'))
        OR (r.nombre = 'ALMACENERO' AND p.accion = 'CONSULTAR'))
   AND NOT EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso);
