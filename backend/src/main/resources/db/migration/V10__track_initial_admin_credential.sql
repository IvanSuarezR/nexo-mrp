ALTER TABLE usuario
    ADD COLUMN credencial_inicial BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE usuario
SET credencial_inicial = TRUE
WHERE email = 'admin@nexomrp.local';
