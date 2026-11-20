-- V56 (Sprint 3, Eva): inventario físico y conciliación (HU-15). Una toma congela el saldo del sistema de un almacén,
-- se cuenta artículo por artículo y, al aprobarla, las diferencias se ajustan con origen INVENTARIO_FISICO.
CREATE TABLE toma_inventario (
    id_toma BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    codigo VARCHAR(30) NOT NULL,
    id_almacen BIGINT NOT NULL REFERENCES almacen(id_almacen),
    estado VARCHAR(20) NOT NULL DEFAULT 'ABIERTA' CHECK (estado IN ('ABIERTA', 'APROBADA', 'ANULADA')),
    observaciones VARCHAR(500),
    abierta_por VARCHAR(150),
    aprobada_por VARCHAR(150),
    fecha_apertura TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cierre TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_toma_inventario_codigo UNIQUE (id_empresa, codigo)
);

-- Solo una toma abierta por almacén a la vez.
CREATE UNIQUE INDEX uq_toma_abierta_por_almacen ON toma_inventario(id_empresa, id_almacen) WHERE estado = 'ABIERTA';

CREATE TABLE toma_inventario_linea (
    id_linea BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_toma BIGINT NOT NULL REFERENCES toma_inventario(id_toma) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo),
    cantidad_sistema NUMERIC(14,4) NOT NULL,
    cantidad_contada NUMERIC(14,4) CHECK (cantidad_contada >= 0),
    contado_por VARCHAR(150),
    CONSTRAINT uq_toma_linea_articulo UNIQUE (id_toma, id_articulo)
);

CREATE INDEX idx_toma_linea_toma ON toma_inventario_linea(id_toma);

-- Aprobar el ajuste es un permiso aparte (Sp3-23): quien cuenta no siempre puede ajustar el stock.
INSERT INTO permiso (modulo, accion) VALUES ('INVENTARIO', 'AJUSTAR') ON CONFLICT (modulo, accion) DO NOTHING;

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
  FROM rol r
  JOIN permiso p ON p.modulo = 'INVENTARIO' AND p.accion = 'AJUSTAR'
 WHERE r.nombre = 'ADMINISTRADOR'
   AND NOT EXISTS (SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso);
