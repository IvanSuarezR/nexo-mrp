-- V58 (Sprint 3, Bruno): consumo real de cada cierre de una orden de producción (HU-33). Guarda lo teórico según
-- la lista de materiales y lo que realmente salió del almacén, para el reporte de merma real contra la teórica.
CREATE TABLE orden_produccion_consumo (
    id_consumo BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_orden_produccion BIGINT NOT NULL REFERENCES orden_produccion(id_orden_produccion) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo),
    cantidad_producida NUMERIC(14,4) NOT NULL CHECK (cantidad_producida > 0),
    cantidad_estandar NUMERIC(14,4) NOT NULL CHECK (cantidad_estandar >= 0),
    cantidad_teorica NUMERIC(14,4) NOT NULL CHECK (cantidad_teorica >= 0),
    cantidad_real NUMERIC(14,4) NOT NULL CHECK (cantidad_real >= 0),
    merma_teorica NUMERIC(7,2) NOT NULL DEFAULT 0,
    registrado_por VARCHAR(150),
    fecha TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_consumo_orden ON orden_produccion_consumo(id_orden_produccion);
CREATE INDEX idx_consumo_articulo_fecha ON orden_produccion_consumo(id_empresa, id_articulo, fecha);
