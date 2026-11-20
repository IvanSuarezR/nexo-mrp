-- V55 (Sprint 3, Eva): lotes y vencimientos (HU-14).

-- 1. Cada artículo decide si se maneja por lote (alimentos, químicos, pinturas…).
ALTER TABLE articulo ADD COLUMN controla_lote BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Cada movimiento puede llevar su lote y vencimiento; el Kárdex los muestra.
ALTER TABLE movimiento_inventario
    ADD COLUMN lote VARCHAR(60),
    ADD COLUMN fecha_vencimiento DATE;

-- 3. Saldo por lote. La suma de los lotes de un artículo en un almacén no supera su saldo (stock); el stock anterior
--    a activar los lotes queda "sin lote" y se despacha después de los lotes.
CREATE TABLE lote_stock (
    id_lote BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE CASCADE,
    id_almacen BIGINT NOT NULL REFERENCES almacen(id_almacen) ON DELETE CASCADE,
    lote VARCHAR(60) NOT NULL,
    fecha_vencimiento DATE,
    cantidad NUMERIC(14,4) NOT NULL DEFAULT 0 CHECK (cantidad >= 0),
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_lote_stock UNIQUE (id_empresa, id_articulo, id_almacen, lote)
);

CREATE INDEX idx_lote_stock_vencimiento ON lote_stock(id_empresa, fecha_vencimiento) WHERE cantidad > 0;

-- 4. Alerta de lote por vencer (Sp3-21).
ALTER TABLE notificacion DROP CONSTRAINT IF EXISTS notificacion_tipo_check;
ALTER TABLE notificacion ADD CONSTRAINT notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR', 'LOTE_POR_VENCER'));
ALTER TABLE preferencia_notificacion DROP CONSTRAINT IF EXISTS preferencia_notificacion_tipo_check;
ALTER TABLE preferencia_notificacion ADD CONSTRAINT preferencia_notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR', 'LOTE_POR_VENCER'));
