-- V43: el ajuste directo de la suscripción que hace el Super Admin también queda en la auditoría de
-- pagos. Sin esta acción en la restricción, PostgreSQL rechazaba el ajuste (H2 no aplica la restricción).
ALTER TABLE saas_pago_auditoria
    DROP CONSTRAINT IF EXISTS saas_pago_auditoria_accion_check;

ALTER TABLE saas_pago_auditoria
    ADD CONSTRAINT saas_pago_auditoria_accion_check
        CHECK (accion IN ('APROBAR_PAGO', 'RECHAZAR_PAGO', 'APROBAR_UPGRADE', 'RECHAZAR_UPGRADE',
                          'AJUSTE_SUPER_ADMIN'));
