-- V45: Gratis con el ciclo MRP completo y sin vencimiento, planes editables por el Super Admin y ajustes
-- de la plataforma. Referencia de mercado (11/2026): Katana da todo con 30 SKU, Odoo una app completa y
-- Zoho Inventory 2 almacenes; el plan gratuito se limita por volumen, no quitando la planificación.

-- 1. Cada plan guarda su descripción y se puede retirar del catálogo sin borrarlo.
ALTER TABLE plan_suscripcion
    ADD COLUMN descripcion VARCHAR(300),
    ADD COLUMN activo BOOLEAN NOT NULL DEFAULT TRUE;

UPDATE plan_suscripcion SET descripcion = CASE UPPER(nombre)
    WHEN 'GRATIS' THEN 'El ciclo MRP completo para empezar: pedidos, plan maestro y cálculo de materiales. Sin tarjeta y sin vencimiento.'
    WHEN 'BASICO' THEN 'Para talleres y pymes: más usuarios y artículos, proveedores y respaldos automáticos.'
    WHEN 'INTERMEDIO' THEN 'Para la mediana industria: reportes, consultas y tablero BI con exportación a Excel y PDF.'
    WHEN 'AVANZADO' THEN 'Todo NexoMRP sin límite de usuarios ni artículos, con reportes en lenguaje natural y por voz.'
END;

-- 2. Gratis: menos volumen, pero puede registrar pedidos, armar el plan maestro y correr el MRP.
UPDATE plan_suscripcion SET max_usuarios = 3, max_almacenes = 2, max_articulos = 100
 WHERE UPPER(nombre) = 'GRATIS';

INSERT INTO plan_modulo (id_plan, modulo)
SELECT p.id_plan, m.modulo
  FROM plan_suscripcion p
 CROSS JOIN (VALUES ('DEMANDA_PEDIDOS'), ('MPS'), ('MOTOR_MRP')) AS m(modulo)
 WHERE UPPER(p.nombre) IN ('GRATIS', 'BASICO')
   AND NOT EXISTS (SELECT 1 FROM plan_modulo pm WHERE pm.id_plan = p.id_plan AND pm.modulo = m.modulo);

-- 3. El plan gratuito no vence: la vigencia queda vacía.
ALTER TABLE suscripcion_empresa ALTER COLUMN fecha_fin DROP NOT NULL;

UPDATE suscripcion_empresa s
   SET fecha_fin = NULL, metodo_pago = 'GRATIS'
  FROM plan_suscripcion p
 WHERE s.id_plan = p.id_plan AND UPPER(p.nombre) = 'GRATIS' AND s.estado = 'ACTIVA';

-- 4. Los cobros que no pasan por una aprobación también quedan en la auditoría de pagos.
ALTER TABLE saas_pago_auditoria
    DROP CONSTRAINT IF EXISTS saas_pago_auditoria_accion_check;

ALTER TABLE saas_pago_auditoria
    ADD CONSTRAINT saas_pago_auditoria_accion_check
        CHECK (accion IN ('APROBAR_PAGO', 'RECHAZAR_PAGO', 'APROBAR_UPGRADE', 'RECHAZAR_UPGRADE',
                          'AJUSTE_SUPER_ADMIN', 'PAGO_TARJETA', 'PAGO_COMPROBANTE', 'ALTA_PLATAFORMA'));

-- 5. Ajustes de la plataforma que el Super Admin cambia sin desplegar.
CREATE TABLE plataforma_ajuste (
    clave VARCHAR(60) PRIMARY KEY,
    valor TEXT,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_por VARCHAR(150)
);

INSERT INTO plataforma_ajuste (clave, valor) VALUES ('cobro.aprobar_comprobantes', 'true');
