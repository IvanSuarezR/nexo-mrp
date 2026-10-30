ALTER TABLE suscripcion_empresa
    ADD COLUMN payment_intent_id VARCHAR(100);

CREATE UNIQUE INDEX uq_suscripcion_payment_intent_id
    ON suscripcion_empresa (payment_intent_id)
    WHERE payment_intent_id IS NOT NULL;
