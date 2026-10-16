-- HU-42: centro de notificaciones, preferencias y permisos.
CREATE TABLE notificacion (
    id_notificacion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario BIGINT NOT NULL,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP')),
    severidad VARCHAR(20) NOT NULL CHECK (severidad IN ('INFORMATIVA', 'ADVERTENCIA', 'CRITICA')),
    titulo VARCHAR(160) NOT NULL,
    detalle VARCHAR(1000) NOT NULL,
    id_articulo BIGINT NULL,
    origen VARCHAR(80) NOT NULL,
    referencia_evento VARCHAR(160) NOT NULL,
    clave_deduplicacion VARCHAR(220) NOT NULL,
    ruta_destino VARCHAR(255),
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    creada_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    leida_en TIMESTAMP WITH TIME ZONE NULL,
    CONSTRAINT uq_notificacion_usuario_evento UNIQUE (id_usuario, clave_deduplicacion),
    CONSTRAINT fk_notificacion_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    CONSTRAINT fk_notificacion_articulo FOREIGN KEY (id_articulo)
        REFERENCES articulo(id_articulo) ON DELETE SET NULL
);

CREATE TABLE preferencia_notificacion (
    id_preferencia BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_usuario BIGINT NOT NULL,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('STOCK_BAJO', 'EXCEPCION_MRP')),
    habilitada BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_preferencia_usuario_tipo UNIQUE (id_usuario, tipo),
    CONSTRAINT fk_preferencia_usuario FOREIGN KEY (id_usuario)
        REFERENCES usuario(id_usuario) ON DELETE CASCADE
);

CREATE INDEX idx_notificacion_usuario_fecha ON notificacion(id_usuario, creada_en DESC);
CREATE INDEX idx_notificacion_usuario_leida ON notificacion(id_usuario, leida);

INSERT INTO permiso (modulo, accion)
SELECT 'NOTIFICACIONES', 'CONSULTAR'
WHERE NOT EXISTS (
    SELECT 1 FROM permiso WHERE modulo = 'NOTIFICACIONES' AND accion = 'CONSULTAR'
);

INSERT INTO permiso (modulo, accion)
SELECT 'NOTIFICACIONES', 'EDITAR'
WHERE NOT EXISTS (
    SELECT 1 FROM permiso WHERE modulo = 'NOTIFICACIONES' AND accion = 'EDITAR'
);

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
JOIN permiso p ON p.modulo = 'NOTIFICACIONES'
WHERE r.nombre IN ('ADMINISTRADOR', 'PLANIFICADOR')
  AND NOT EXISTS (
      SELECT 1 FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
