-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V3: ESQUEMA MRP SPRINT 1 (HU-04 -> HU-13)
-- =============================================================================

-- 1. Configuración general y parámetros del sistema
CREATE TABLE parametro_sistema (
    id_configuracion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    horizonte_semanas INT NOT NULL DEFAULT 12,
    unidad_tiempo_defecto VARCHAR(20) NOT NULL DEFAULT 'SEMANA',
    moneda VARCHAR(10) NOT NULL DEFAULT 'BOB',
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    actualizado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE calendario_fabrica (
    id_calendario BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fecha DATE NOT NULL UNIQUE,
    es_laborable BOOLEAN NOT NULL DEFAULT TRUE,
    motivo_no_laborable VARCHAR(150)
);

-- 2. Catálogo de artículos y parámetros de planificación
CREATE TABLE unidad_medida (
    id_unidad BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(50) NOT NULL UNIQUE,
    simbolo VARCHAR(10) NOT NULL UNIQUE
);

CREATE TABLE articulo (
    id_articulo BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_unidad BIGINT NOT NULL,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(255) NOT NULL,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('PRODUCTO_TERMINADO', 'SUBENSAMBLE', 'COMPONENTE', 'MATERIA_PRIMA')),
    origen VARCHAR(20) NOT NULL DEFAULT 'COMPRADO' CHECK (origen IN ('COMPRADO', 'FABRICADO', 'FANTASMA')),
    lead_time INT NOT NULL DEFAULT 0 CHECK (lead_time >= 0),
    clasificacion_abc CHAR(1) NOT NULL DEFAULT 'C' CHECK (clasificacion_abc IN ('A', 'B', 'C')),
    low_level_code INT NOT NULL DEFAULT 0 CHECK (low_level_code >= 0),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    consumo_anual NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (consumo_anual >= 0),
    abc_manual BOOLEAN NOT NULL DEFAULT FALSE,
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_articulo_unidad FOREIGN KEY (id_unidad) 
        REFERENCES unidad_medida(id_unidad) ON DELETE RESTRICT
);

CREATE TABLE parametro_planificacion (
    id_parametro BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_articulo BIGINT NOT NULL UNIQUE,
    stock_seguridad NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (stock_seguridad >= 0),
    punto_reorden NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (punto_reorden >= 0),
    lote_minimo NUMERIC(14, 4) NOT NULL DEFAULT 1.0 CHECK (lote_minimo > 0),
    lote_multiplo NUMERIC(14, 4) NOT NULL DEFAULT 1.0 CHECK (lote_multiplo > 0),
    politica_lote VARCHAR(30) NOT NULL DEFAULT 'LOTE_A_LOTE' 
        CHECK (politica_lote IN ('LOTE_A_LOTE', 'CANTIDAD_FIJA', 'POQ')),
    CONSTRAINT fk_parametro_articulo FOREIGN KEY (id_articulo) 
        REFERENCES articulo(id_articulo) ON DELETE CASCADE
);

-- 3. Lista de materiales multinivel (BOM)
CREATE TABLE bom (
    id_bom BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_articulo BIGINT NOT NULL,
    fecha DATE NOT NULL DEFAULT CURRENT_DATE,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO' CHECK (estado IN ('ACTIVO', 'INACTIVO', 'BORRADOR')),
    CONSTRAINT fk_bom_articulo_padre FOREIGN KEY (id_articulo) 
        REFERENCES articulo(id_articulo) ON DELETE RESTRICT
);

CREATE TABLE bom_detalle (
    id_detalle BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_bom BIGINT NOT NULL,
    id_articulo_componente BIGINT NOT NULL,
    cantidad NUMERIC(14, 4) NOT NULL CHECK (cantidad > 0),
    merma NUMERIC(5, 2) NOT NULL DEFAULT 0.00 CHECK (merma >= 0 AND merma < 100),
    CONSTRAINT uq_bom_componente UNIQUE (id_bom, id_articulo_componente),
    CONSTRAINT fk_bom_detalle_cabecera FOREIGN KEY (id_bom) 
        REFERENCES bom(id_bom) ON DELETE CASCADE,
    CONSTRAINT fk_bom_detalle_componente FOREIGN KEY (id_articulo_componente) 
        REFERENCES articulo(id_articulo) ON DELETE RESTRICT
);

-- 4. Gestión de almacenes e inventarios
CREATE TABLE almacen (
    id_almacen BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL UNIQUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE ubicacion (
    id_ubicacion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_almacen BIGINT NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    CONSTRAINT uq_almacen_ubicacion UNIQUE (id_almacen, nombre),
    CONSTRAINT fk_ubicacion_almacen FOREIGN KEY (id_almacen) 
        REFERENCES almacen(id_almacen) ON DELETE CASCADE
);

CREATE TABLE stock (
    id_stock BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_articulo BIGINT NOT NULL,
    id_almacen BIGINT NOT NULL,
    cantidad_disponible NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (cantidad_disponible >= 0),
    cantidad_reservada NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (cantidad_reservada >= 0),
    CONSTRAINT uq_articulo_almacen UNIQUE (id_articulo, id_almacen),
    CONSTRAINT fk_stock_articulo FOREIGN KEY (id_articulo) 
        REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_almacen FOREIGN KEY (id_almacen) 
        REFERENCES almacen(id_almacen) ON DELETE RESTRICT
);

CREATE TABLE movimiento_inventario (
    id_movimiento BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_articulo BIGINT NOT NULL,
    id_almacen BIGINT NOT NULL,
    id_usuario BIGINT NOT NULL,
    id_ubicacion BIGINT NULL,
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('ENTRADA', 'SALIDA', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO')),
    cantidad NUMERIC(14, 4) NOT NULL CHECK (cantidad > 0),
    fecha TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    motivo VARCHAR(255) NOT NULL,
    CONSTRAINT fk_movimiento_articulo FOREIGN KEY (id_articulo) 
        REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    CONSTRAINT fk_movimiento_almacen FOREIGN KEY (id_almacen) 
        REFERENCES almacen(id_almacen) ON DELETE RESTRICT,
    CONSTRAINT fk_movimiento_usuario FOREIGN KEY (id_usuario) 
        REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    CONSTRAINT fk_movimiento_ubicacion FOREIGN KEY (id_ubicacion) 
        REFERENCES ubicacion(id_ubicacion) ON DELETE RESTRICT
);

-- 5. Índices de rendimiento
CREATE INDEX idx_articulo_codigo ON articulo(codigo);
CREATE INDEX idx_articulo_tipo ON articulo(tipo);
CREATE INDEX idx_articulo_low_level ON articulo(low_level_code);
CREATE INDEX idx_bom_articulo ON bom(id_articulo);
CREATE INDEX idx_bom_detalle_bom ON bom_detalle(id_bom);
CREATE INDEX idx_bom_detalle_comp ON bom_detalle(id_articulo_componente);
CREATE INDEX idx_mov_articulo_fecha ON movimiento_inventario(id_articulo, fecha DESC);
CREATE INDEX idx_mov_ubicacion ON movimiento_inventario(id_ubicacion);
