-- V26: amplia la longitud de estado para admitir PENDIENTE_VERIFICACION (22 caracteres).
-- V24 agregó el valor al CHECK, pero la columna seguía siendo VARCHAR(20).
ALTER TABLE suscripcion_empresa
    ALTER COLUMN estado TYPE VARCHAR(30);
