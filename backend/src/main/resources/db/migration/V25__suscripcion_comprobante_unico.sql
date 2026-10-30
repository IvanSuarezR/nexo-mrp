-- =============================================================================
-- V25: Un comprobante bancario (QR/transferencia) solo puede usarse una vez.
-- Indice unico parcial: las suscripciones sin comprobante (GRATIS, tarjeta)
-- tienen referencia_pago NULL y no participan. El servicio normaliza la
-- referencia a mayusculas para que 'tx-123456' y 'TX-123456' colisionen.
-- =============================================================================

UPDATE suscripcion_empresa
   SET referencia_pago = UPPER(TRIM(referencia_pago))
 WHERE referencia_pago IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_suscripcion_referencia_pago
    ON suscripcion_empresa (referencia_pago)
    WHERE referencia_pago IS NOT NULL;
