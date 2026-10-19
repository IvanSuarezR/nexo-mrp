-- =============================================================================
-- SPRINT 2 - HU-16: PEDIDOS DE CLIENTES (Sp2-01)
-- NOTA: V12 porque V11 ya lo usa HU-42 (notificaciones). Si otra rama integra un V12 antes, renumerar al siguiente libre.
-- =============================================================================

CREATE TABLE pedido_cliente (
    id_pedido BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cliente_nombre VARCHAR(150) NOT NULL,
    cliente_contacto VARCHAR(150),
    fecha_registro DATE NOT NULL DEFAULT CURRENT_DATE,
    fecha_comprometida DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'FIRME' CHECK (estado IN ('FIRME', 'CANCELADO')),
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_pedido_fecha_comprometida CHECK (fecha_comprometida >= fecha_registro)
);

CREATE TABLE pedido_cliente_detalle (
    id_detalle BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pedido BIGINT NOT NULL,
    id_articulo BIGINT NOT NULL,
    cantidad NUMERIC(14, 4) NOT NULL CHECK (cantidad > 0),
    CONSTRAINT fk_pedido_detalle_pedido FOREIGN KEY (id_pedido)
        REFERENCES pedido_cliente(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_pedido_detalle_articulo FOREIGN KEY (id_articulo)
        REFERENCES articulo(id_articulo) ON DELETE RESTRICT
);

CREATE INDEX idx_pedido_cliente_estado_fecha ON pedido_cliente (estado, fecha_comprometida);
CREATE INDEX idx_pedido_detalle_pedido ON pedido_cliente_detalle (id_pedido);
CREATE INDEX idx_pedido_detalle_articulo ON pedido_cliente_detalle (id_articulo);
