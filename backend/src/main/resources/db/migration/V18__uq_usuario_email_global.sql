-- V18: Restricción de unicidad global de email (SCRUM-177).
-- Garantiza que un correo electrónico no pueda repetirse en la plataforma multi-tenant.
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_email_global ON usuario (lower(email));
