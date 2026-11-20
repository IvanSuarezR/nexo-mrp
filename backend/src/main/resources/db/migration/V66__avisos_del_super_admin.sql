-- HU-46: el Super Admin también recibe avisos en el teléfono (pagos por verificar, empresas nuevas). No pertenece a
-- ninguna empresa, así que su teléfono se registra sin empresa.
ALTER TABLE dispositivo_push ALTER COLUMN id_empresa DROP NOT NULL;
