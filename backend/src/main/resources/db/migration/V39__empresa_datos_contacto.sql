-- Datos de contacto corporativo que recoge el registro de la empresa: correo, teléfono y ciudad.
ALTER TABLE empresa ADD COLUMN correo_contacto VARCHAR(150);
ALTER TABLE empresa ADD COLUMN telefono VARCHAR(30);
ALTER TABLE empresa ADD COLUMN ciudad VARCHAR(100);
