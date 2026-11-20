-- V63 (Sprint 3, Yavita): detección de anomalías (HU-36). Consumos semanales fuera de lo normal y plazos de entrega de
-- proveedores mucho más largos que lo pactado; cada una se avisa una vez (tipo de notificación ANOMALIA).
CREATE TABLE anomalia_detectada (
    id_anomalia BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('CONSUMO', 'PLAZO_PROVEEDOR')),
    clave VARCHAR(120) NOT NULL,
    id_articulo BIGINT REFERENCES articulo(id_articulo) ON DELETE CASCADE,
    id_proveedor BIGINT REFERENCES proveedor(id_proveedor) ON DELETE CASCADE,
    periodo DATE NOT NULL,
    valor NUMERIC(14,4) NOT NULL,
    esperado NUMERIC(14,4) NOT NULL,
    puntaje NUMERIC(8,2) NOT NULL,
    descripcion VARCHAR(500) NOT NULL,
    motor VARCHAR(60) NOT NULL,
    revisada BOOLEAN NOT NULL DEFAULT FALSE,
    detectada_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_anomalia_clave UNIQUE (id_empresa, clave)
);

ALTER TABLE notificacion DROP CONSTRAINT IF EXISTS notificacion_tipo_check;
ALTER TABLE notificacion ADD CONSTRAINT notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR', 'LOTE_POR_VENCER', 'ANOMALIA'));
ALTER TABLE preferencia_notificacion DROP CONSTRAINT IF EXISTS preferencia_notificacion_tipo_check;
ALTER TABLE preferencia_notificacion ADD CONSTRAINT preferencia_notificacion_tipo_check
    CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP', 'COMPRA_POR_APROBAR', 'LOTE_POR_VENCER', 'ANOMALIA'));
