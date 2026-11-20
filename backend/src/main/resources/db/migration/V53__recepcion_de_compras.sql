-- V53 (Sprint 3, Eva): recepción total o parcial de órdenes de compra (HU-27). Cada recepción crea las entradas
-- al almacén (origen RECEPCION_COMPRA en el Kárdex) y su fecha alimenta la evaluación de proveedores (HU-29).
CREATE TABLE recepcion_compra (
    id_recepcion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_orden_compra BIGINT NOT NULL REFERENCES orden_compra(id_orden_compra) ON DELETE CASCADE,
    codigo VARCHAR(30) NOT NULL,
    id_almacen BIGINT NOT NULL REFERENCES almacen(id_almacen),
    fecha DATE NOT NULL,
    recibido_por VARCHAR(150),
    observaciones VARCHAR(500),
    creado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recepcion_compra_codigo UNIQUE (id_empresa, codigo)
);

CREATE INDEX idx_recepcion_compra_orden ON recepcion_compra(id_orden_compra);

CREATE TABLE recepcion_compra_linea (
    id_recepcion_linea BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_recepcion BIGINT NOT NULL REFERENCES recepcion_compra(id_recepcion) ON DELETE CASCADE,
    id_linea BIGINT NOT NULL REFERENCES orden_compra_linea(id_linea) ON DELETE CASCADE,
    cantidad NUMERIC(14,4) NOT NULL CHECK (cantidad > 0),
    lote VARCHAR(60),
    fecha_vencimiento DATE
);

CREATE INDEX idx_recepcion_linea_recepcion ON recepcion_compra_linea(id_recepcion);

INSERT INTO permiso (modulo, accion) VALUES ('COMPRAS', 'RECIBIR') ON CONFLICT (modulo, accion) DO NOTHING;

-- ADMINISTRADOR, ALMACENERO (recibe en el almacén) y COMPRADOR.
INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r
  JOIN permiso p ON p.modulo = 'COMPRAS' AND p.accion = 'RECIBIR'
 WHERE r.nombre IN ('ADMINISTRADOR', 'ALMACENERO', 'COMPRADOR')
   AND NOT EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso);
