-- Corrige el correo de la cuenta administrativa inicial.
UPDATE usuario
SET email = 'admin@nexomrp.local'
WHERE email = 'admin@nexo.local';
