-- V11 incluyó una credencial pública conocida para la cuenta de superadministración.
-- Se invalida únicamente ese hash de semilla; el inicializador la reemplaza usando
-- SUPERADMIN_PASSWORD y PasswordEncoder al arrancar.
UPDATE usuario
   SET password_hash = '!',
       credencial_inicial = TRUE,
       activo = FALSE
 WHERE tipo_usuario = 'SUPER_ADMIN'
   AND email = 'superadmin@nexomrp.com'
   AND password_hash = '$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm';
