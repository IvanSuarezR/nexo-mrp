ALTER TABLE mensaje_excepcion_mrp
    ADD COLUMN severidad VARCHAR(20) NOT NULL DEFAULT 'ADVERTENCIA'
    CHECK (severidad IN ('INFORMATIVA', 'ADVERTENCIA', 'CRITICA'));

UPDATE mensaje_excepcion_mrp
SET severidad = 'CRITICA'
WHERE tipo_excepcion = 'LEAD_TIME_VENCIDO';
