-- La migración V11 sembró el SUPER_ADMIN con una contraseña conocida (Admin123!).
-- Se marca como credencial inicial y se bloquea hasta que el backend la sincronice
-- desde SUPER_ADMIN_PASSWORD al arrancar.
UPDATE usuario
SET credencial_inicial = TRUE,
    password_hash = '!',
    activo = FALSE
WHERE tipo_usuario = 'SUPER_ADMIN'
  AND email = 'superadmin@nexomrp.com'
  AND password_hash = '$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm';
