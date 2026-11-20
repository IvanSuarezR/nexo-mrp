-- V57 (Sprint 3, Bruno): versionado de la lista de materiales (HU-09). Cada BOM es una versión de la estructura de su
-- artículo, con fechas de vigencia. La activa es la vigente hoy; una PROGRAMADA entra en vigencia en una fecha futura y
-- el MRP la usa desde esa semana (Sp3-25).
ALTER TABLE bom
    ADD COLUMN version INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN vigente_desde DATE,
    ADD COLUMN vigente_hasta DATE,
    ADD COLUMN nota_version VARCHAR(300);

ALTER TABLE bom DROP CONSTRAINT IF EXISTS bom_estado_check;
ALTER TABLE bom ADD CONSTRAINT bom_estado_check CHECK (estado IN ('ACTIVO', 'INACTIVO', 'BORRADOR', 'PROGRAMADA'));

-- Las BOM que ya existían quedan numeradas por antigüedad dentro de su artículo; la activa rige desde su fecha.
UPDATE bom b SET version = v.numero
  FROM (SELECT id_bom, ROW_NUMBER() OVER (PARTITION BY id_articulo ORDER BY id_bom) AS numero FROM bom) v
 WHERE v.id_bom = b.id_bom;
UPDATE bom SET vigente_desde = fecha WHERE estado = 'ACTIVO';

CREATE UNIQUE INDEX uq_bom_articulo_version ON bom(id_empresa, id_articulo, version);
