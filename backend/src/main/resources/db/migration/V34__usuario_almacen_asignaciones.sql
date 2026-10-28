-- Asignación de uno o varios almacenes a usuarios ALMACENERO.
CREATE TABLE usuario_almacen (
    id_usuario BIGINT NOT NULL,
    id_almacen BIGINT NOT NULL,
    CONSTRAINT pk_usuario_almacen PRIMARY KEY (id_usuario, id_almacen),
    CONSTRAINT fk_usuario_almacen_usuario
        FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    CONSTRAINT fk_usuario_almacen_almacen
        FOREIGN KEY (id_almacen) REFERENCES almacen(id_almacen) ON DELETE CASCADE
);

CREATE INDEX idx_usuario_almacen_almacen ON usuario_almacen(id_almacen);
