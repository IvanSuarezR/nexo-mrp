-- =============================================================================
-- V24: Amplia el CHECK de estado de suscripcion_empresa.
-- V11 solo permitia ACTIVA/SUSPENDIDA/VENCIDA, por lo que el cambio de estado
-- a CANCELADA (consola SUPER_ADMIN) y el pago por QR (PENDIENTE_VERIFICACION)
-- fallaban con violacion de restriccion.
-- =============================================================================

ALTER TABLE suscripcion_empresa DROP CONSTRAINT IF EXISTS suscripcion_empresa_estado_check;

ALTER TABLE suscripcion_empresa ADD CONSTRAINT suscripcion_empresa_estado_check
    CHECK (estado IN ('ACTIVA', 'SUSPENDIDA', 'VENCIDA', 'CANCELADA', 'PENDIENTE_VERIFICACION'));
