-- Hasta qué registro se copió cada cadena de la bitácora a los archivos cifrados. La copia se arma
-- desde la base de datos, así un reinicio o una falla del almacenamiento no pierden registros.
CREATE TABLE bitacora_volcado (
    clave VARCHAR(40) PRIMARY KEY,
    ultimo_id BIGINT NOT NULL DEFAULT 0,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Lo registrado antes de esta versión ya se copió con el mecanismo anterior (en memoria).
INSERT INTO bitacora_volcado (clave, ultimo_id)
SELECT CASE WHEN id_empresa IS NULL THEN 'PLATAFORMA' ELSE 'EMPRESA-' || id_empresa END, MAX(id_registro)
FROM bitacora_auditoria
GROUP BY id_empresa;
