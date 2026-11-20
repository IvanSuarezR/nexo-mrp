-- V61 (Sprint 3, Pizarro): parámetros de planificación recomendados con IA (HU-35). Cada sugerencia guarda los valores
-- de ese momento y los propuestos; aceptarla los aplica al artículo y descartarla la deja registrada.
CREATE TABLE sugerencia_parametro (
    id_sugerencia BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE CASCADE,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'ACEPTADA', 'DESCARTADA')),
    stock_seguridad_actual NUMERIC(14,4) NOT NULL,
    punto_reorden_actual NUMERIC(14,4) NOT NULL,
    lote_minimo_actual NUMERIC(14,4) NOT NULL,
    stock_seguridad_sugerido NUMERIC(14,4) NOT NULL,
    punto_reorden_sugerido NUMERIC(14,4) NOT NULL,
    lote_minimo_sugerido NUMERIC(14,4) NOT NULL,
    demanda_semanal NUMERIC(14,4) NOT NULL,
    nivel_servicio INTEGER NOT NULL,
    motivo VARCHAR(500) NOT NULL,
    motor VARCHAR(60) NOT NULL,
    creada_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resuelta_por VARCHAR(150),
    resuelta_en TIMESTAMP WITH TIME ZONE
);

-- Una sola sugerencia pendiente por artículo: recalcular reemplaza la anterior.
CREATE UNIQUE INDEX uq_sugerencia_pendiente ON sugerencia_parametro(id_empresa, id_articulo) WHERE estado = 'PENDIENTE';
