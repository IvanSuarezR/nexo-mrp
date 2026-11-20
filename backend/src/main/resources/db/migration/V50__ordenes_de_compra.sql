-- V50 (Sprint 3, Martinez): órdenes de compra (HU-26) y su aprobación (HU-28).

-- 1. Órdenes de compra: una por proveedor. id_orden_planificada (en las líneas) es una referencia sin llave
--    foránea: los respaldos restauran el MRP por separado y una llave rompería esa restauración.
CREATE TABLE orden_compra (
    id_orden_compra BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    codigo VARCHAR(30) NOT NULL,
    id_proveedor BIGINT NOT NULL REFERENCES proveedor(id_proveedor),
    estado VARCHAR(20) NOT NULL DEFAULT 'BORRADOR'
        CHECK (estado IN ('BORRADOR', 'POR_APROBAR', 'APROBADA', 'RECHAZADA', 'PARCIAL', 'RECIBIDA', 'CANCELADA')),
    fecha_emision DATE NOT NULL,
    fecha_entrega DATE NOT NULL,
    observaciones VARCHAR(500),
    motivo VARCHAR(500),
    creado_por VARCHAR(150),
    enviado_por VARCHAR(150),
    fecha_envio TIMESTAMP WITH TIME ZONE,
    aprobado_por VARCHAR(150),
    fecha_aprobacion TIMESTAMP WITH TIME ZONE,
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_orden_compra_codigo UNIQUE (id_empresa, codigo)
);

CREATE INDEX idx_orden_compra_estado ON orden_compra(id_empresa, estado);
CREATE INDEX idx_orden_compra_proveedor ON orden_compra(id_proveedor);

CREATE TABLE orden_compra_linea (
    id_linea BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_orden_compra BIGINT NOT NULL REFERENCES orden_compra(id_orden_compra) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo),
    cantidad NUMERIC(14,4) NOT NULL CHECK (cantidad > 0),
    precio_unitario NUMERIC(14,4) NOT NULL DEFAULT 0 CHECK (precio_unitario >= 0),
    cantidad_recibida NUMERIC(14,4) NOT NULL DEFAULT 0 CHECK (cantidad_recibida >= 0),
    fecha_requerida DATE,
    id_orden_planificada BIGINT
);

CREATE INDEX idx_orden_compra_linea_orden ON orden_compra_linea(id_orden_compra);
CREATE INDEX idx_orden_compra_linea_planificada ON orden_compra_linea(id_orden_planificada)
    WHERE id_orden_planificada IS NOT NULL;

-- 2. Permisos: consultar, crear y enviar, y aprobar o rechazar (HU-28).
INSERT INTO permiso (modulo, accion) VALUES ('COMPRAS', 'CONSULTAR'), ('COMPRAS', 'CREAR'), ('COMPRAS', 'APROBAR')
ON CONFLICT (modulo, accion) DO NOTHING;

-- ADMINISTRADOR: todo, también aprobar. COMPRADOR: consultar y crear (no se aprueba sus propias compras).
-- PLANIFICADOR y ALMACENERO: consultar.
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r
  JOIN permiso p ON p.modulo = 'COMPRAS'
 WHERE (r.nombre = 'ADMINISTRADOR'
        OR (r.nombre = 'COMPRADOR' AND p.accion IN ('CONSULTAR', 'CREAR'))
        OR (r.nombre IN ('PLANIFICADOR', 'ALMACENERO') AND p.accion = 'CONSULTAR'))
   AND NOT EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso);

-- 3. Alerta de compra por aprobar (HU-28) en el centro de notificaciones y en el teléfono.
ALTER TABLE notificacion DROP CONSTRAINT IF EXISTS notificacion_tipo_check;
ALTER TABLE notificacion ADD CONSTRAINT notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR'));
ALTER TABLE preferencia_notificacion DROP CONSTRAINT IF EXISTS preferencia_notificacion_tipo_check;
ALTER TABLE preferencia_notificacion ADD CONSTRAINT preferencia_notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR'));
