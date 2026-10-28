-- V27: refuerza la unicidad del comprobante normalizado.
-- Detecta colisiones antes de normalizar y falla de forma explícita si existen,
-- en lugar de dejar que el índice único falle con un error genérico.
DO $$
DECLARE
    conflicto TEXT;
BEGIN
    SELECT string_agg(referencia || ' (' || cantidad || 'x)', ', ' ORDER BY referencia)
      INTO conflicto
      FROM (
        SELECT UPPER(TRIM(referencia_pago)) AS referencia,
               COUNT(*) AS cantidad
          FROM suscripcion_empresa
         WHERE referencia_pago IS NOT NULL
         GROUP BY UPPER(TRIM(referencia_pago))
        HAVING COUNT(*) > 1
      ) duplicados;

    IF conflicto IS NOT NULL THEN
        RAISE EXCEPTION 'V27: referencias de comprobante duplicadas tras normalizar: %', conflicto
            USING HINT = 'Corrija las referencias duplicadas antes de aplicar esta migración.';
    END IF;
END $$;

UPDATE suscripcion_empresa
   SET referencia_pago = UPPER(TRIM(referencia_pago))
 WHERE referencia_pago IS NOT NULL;

DROP INDEX IF EXISTS uq_suscripcion_referencia_pago;

CREATE UNIQUE INDEX uq_suscripcion_referencia_pago
    ON suscripcion_empresa (referencia_pago)
    WHERE referencia_pago IS NOT NULL;
