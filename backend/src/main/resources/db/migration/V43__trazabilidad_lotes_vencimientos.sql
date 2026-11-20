-- ============================================================================
-- Migración Flyway: V43__trazabilidad_lotes_vencimientos.sql
-- Módulo: Gestión de Lotes, Vencimientos y Trazabilidad (HU-14)
-- Motor: PostgreSQL 18.x
-- ============================================================================

-- 1. INTEGRIDAD MULTI-TENANT COMPUESTA EN TABLAS EXISTENTES
ALTER TABLE articulo
    ADD CONSTRAINT uq_articulo_empresa_id UNIQUE (id_empresa, id_articulo);

ALTER TABLE almacen
    ADD CONSTRAINT uq_almacen_empresa_id UNIQUE (id_empresa, id_almacen);

ALTER TABLE proveedor
    ADD CONSTRAINT uq_proveedor_empresa_id UNIQUE (id_empresa, id_proveedor);

-- 2. HABILITACIÓN DE SEGUIMIENTO EN ARTÍCULO
ALTER TABLE articulo
    ADD COLUMN maneja_lotes BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. TABLA MAESTRA: LOTE
CREATE TABLE lote (
    id_lote BIGSERIAL NOT NULL,
    id_empresa BIGINT NOT NULL,
    id_articulo BIGINT NOT NULL,
    numero_lote VARCHAR(50) NOT NULL,
    fecha_fabricacion DATE,
    fecha_vencimiento DATE,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
    costo_unitario_adquisicion NUMERIC(14, 4),
    id_proveedor BIGINT,
    notas TEXT,
    creado_por VARCHAR(100),
    creado_en TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    actualizado_en TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,

    CONSTRAINT pk_lote PRIMARY KEY (id_lote),
    CONSTRAINT uq_lote_empresa_id UNIQUE (id_empresa, id_lote),
    CONSTRAINT uq_lote_empresa_articulo_id UNIQUE (id_empresa, id_articulo, id_lote),
    CONSTRAINT uq_lote_empresa_articulo_numero UNIQUE (id_empresa, id_articulo, numero_lote),

    CONSTRAINT fk_lote_empresa FOREIGN KEY (id_empresa)
        REFERENCES empresa(id_empresa) ON DELETE RESTRICT,
    CONSTRAINT fk_lote_articulo_empresa FOREIGN KEY (id_empresa, id_articulo)
        REFERENCES articulo(id_empresa, id_articulo) ON DELETE RESTRICT,
    CONSTRAINT fk_lote_proveedor_empresa FOREIGN KEY (id_empresa, id_proveedor)
        REFERENCES proveedor(id_empresa, id_proveedor) ON DELETE SET NULL (id_proveedor),

    CONSTRAINT chk_lote_estado CHECK (estado IN ('ACTIVO', 'CUARENTENA', 'AGOTADO', 'VENCIDO')),
    CONSTRAINT chk_lote_fechas CHECK (fecha_vencimiento IS NULL OR fecha_fabricacion IS NULL OR fecha_vencimiento >= fecha_fabricacion)
);

CREATE INDEX idx_lote_empresa_articulo ON lote (id_empresa, id_articulo);
CREATE INDEX idx_lote_empresa_fefo ON lote (id_empresa, id_articulo, estado, fecha_vencimiento ASC NULLS LAST);

-- 4. TABLA: STOCK_LOTE (SALDOS POR LOTE Y ALMACÉN)
CREATE TABLE stock_lote (
    id_stock_lote BIGSERIAL NOT NULL,
    id_empresa BIGINT NOT NULL,
    id_lote BIGINT NOT NULL,
    id_almacen BIGINT NOT NULL,
    cantidad_disponible NUMERIC(14, 4) NOT NULL DEFAULT 0.0000,
    actualizado_en TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,

    CONSTRAINT pk_stock_lote PRIMARY KEY (id_stock_lote),
    CONSTRAINT uq_stock_lote_empresa_lote_almacen UNIQUE (id_empresa, id_lote, id_almacen),

    CONSTRAINT fk_stock_lote_empresa FOREIGN KEY (id_empresa)
        REFERENCES empresa(id_empresa) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_lote_lote_empresa FOREIGN KEY (id_empresa, id_lote)
        REFERENCES lote(id_empresa, id_lote) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_lote_almacen_empresa FOREIGN KEY (id_empresa, id_almacen)
        REFERENCES almacen(id_empresa, id_almacen) ON DELETE RESTRICT,

    CONSTRAINT chk_stock_lote_cantidad_positiva CHECK (cantidad_disponible >= 0)
);

CREATE INDEX idx_stock_lote_consulta ON stock_lote (id_empresa, id_lote, id_almacen);

-- 5. ASOCIACIÓN EN MOVIMIENTO_INVENTARIO
ALTER TABLE movimiento_inventario
    ADD COLUMN id_lote BIGINT,
    ADD COLUMN subtipo VARCHAR(30) NOT NULL DEFAULT 'ORDINARIO',
    ADD COLUMN referencia_grupo UUID;

ALTER TABLE movimiento_inventario
    ADD CONSTRAINT chk_movimiento_subtipo
    CHECK (subtipo IN ('ORDINARIO', 'BAJA_VENCIMIENTO', 'BAJA_CUARENTENA', 'REGULARIZACION'));

ALTER TABLE movimiento_inventario
    ADD CONSTRAINT fk_movimiento_lote_articulo_empresa
    FOREIGN KEY (id_empresa, id_articulo, id_lote)
    REFERENCES lote(id_empresa, id_articulo, id_lote) ON DELETE RESTRICT;

ALTER TABLE movimiento_inventario
    ADD CONSTRAINT fk_movimiento_empresa_almacen
    FOREIGN KEY (id_empresa, id_almacen)
    REFERENCES almacen(id_empresa, id_almacen) ON DELETE RESTRICT;

CREATE INDEX idx_movimiento_lote ON movimiento_inventario (id_empresa, id_lote);
CREATE INDEX idx_movimiento_referencia_grupo ON movimiento_inventario (id_empresa, referencia_grupo);

-- 6. TABLA: REGISTRO_REGULARIZACION_LOTE (IDEMPOTENCIA Y AUDITORÍA)
CREATE TABLE registro_regularizacion_lote (
    id_registro BIGSERIAL NOT NULL,
    id_empresa BIGINT NOT NULL,
    clave_idempotencia VARCHAR(64) NOT NULL,
    hash_solicitud VARCHAR(64) NOT NULL,
    referencia_grupo UUID NOT NULL,
    id_articulo BIGINT NOT NULL,
    id_almacen BIGINT NOT NULL,
    id_lote_origen BIGINT NOT NULL,
    id_lote_destino BIGINT NOT NULL,
    cantidad NUMERIC(14, 4) NOT NULL,
    estado_operacion VARCHAR(20) NOT NULL DEFAULT 'PROCESANDO',
    respuesta_json TEXT,
    creado_por VARCHAR(100),
    creado_en TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,

    CONSTRAINT pk_registro_regularizacion PRIMARY KEY (id_registro),
    CONSTRAINT uq_reg_lote_empresa_clave UNIQUE (id_empresa, clave_idempotencia),

    CONSTRAINT fk_reg_empresa FOREIGN KEY (id_empresa)
        REFERENCES empresa(id_empresa) ON DELETE RESTRICT,
    CONSTRAINT fk_reg_empresa_articulo FOREIGN KEY (id_empresa, id_articulo)
        REFERENCES articulo(id_empresa, id_articulo) ON DELETE RESTRICT,
    CONSTRAINT fk_reg_empresa_almacen FOREIGN KEY (id_empresa, id_almacen)
        REFERENCES almacen(id_empresa, id_almacen) ON DELETE RESTRICT,
    CONSTRAINT fk_reg_empresa_art_lote_origen FOREIGN KEY (id_empresa, id_articulo, id_lote_origen)
        REFERENCES lote(id_empresa, id_articulo, id_lote) ON DELETE RESTRICT,
    CONSTRAINT fk_reg_empresa_art_lote_destino FOREIGN KEY (id_empresa, id_articulo, id_lote_destino)
        REFERENCES lote(id_empresa, id_articulo, id_lote) ON DELETE RESTRICT,

    CONSTRAINT chk_reg_lotes_distintos CHECK (id_lote_origen <> id_lote_destino),
    CONSTRAINT chk_reg_cantidad_positiva CHECK (cantidad > 0),
    CONSTRAINT chk_reg_estado CHECK (estado_operacion IN ('PROCESANDO', 'COMPLETADO', 'FALLIDO'))
);

-- 7. REESCRITURA TRANSACCIONAL DE LA FUNCIÓN DISPARADORA DEL INVENTARIO
CREATE OR REPLACE FUNCTION fn_aplicar_movimiento()
RETURNS TRIGGER AS $$
DECLARE
    v_maneja_lotes BOOLEAN;
    v_estado_lote VARCHAR(20);
    v_fecha_vencimiento DATE;
BEGIN
    -- Nivel 1: Sincronización concurrente de artículo
    SELECT a.maneja_lotes INTO v_maneja_lotes
    FROM articulo a
    WHERE a.id_empresa = NEW.id_empresa AND a.id_articulo = NEW.id_articulo
    FOR SHARE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Articulo % no encontrado para la empresa %', NEW.id_articulo, NEW.id_empresa;
    END IF;

    -- Nivel 2: Validación y bloqueo pesimista del Lote
    IF v_maneja_lotes = TRUE THEN
        IF NEW.id_lote IS NULL THEN
            RAISE EXCEPTION 'El articulo % tiene configurado seguimiento por lotes. Debe especificar un id_lote.', NEW.id_articulo;
        END IF;

        -- Bloqueo pesimista para serializar operaciones multialmacén del mismo lote
        SELECT l.estado, l.fecha_vencimiento INTO v_estado_lote, v_fecha_vencimiento
        FROM lote l
        WHERE l.id_empresa = NEW.id_empresa AND l.id_lote = NEW.id_lote
        FOR UPDATE;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Lote % no existe para la empresa %', NEW.id_lote, NEW.id_empresa;
        END IF;

        -- Rechazo explícito si el lote está AGOTADO
        IF v_estado_lote = 'AGOTADO' AND NEW.tipo IN ('SALIDA', 'AJUSTE_NEGATIVO') THEN
            RAISE EXCEPTION 'No se permite registrar movimientos de salida o ajuste negativo en el lote % porque se encuentra AGOTADO', NEW.id_lote;
        END IF;

        -- Reglas de Bajas Excepcionales y Restricciones de Salida
        IF NEW.tipo IN ('SALIDA', 'AJUSTE_NEGATIVO') THEN
            IF v_estado_lote = 'CUARENTENA' THEN
                IF NOT (NEW.tipo = 'AJUSTE_NEGATIVO' AND NEW.subtipo = 'BAJA_CUARENTENA') THEN
                    RAISE EXCEPTION 'El lote % se encuentra en CUARENTENA. Salida no permitida salvo baja excepcional autorizada (subtipo BAJA_CUARENTENA)', NEW.id_lote;
                END IF;
            END IF;

            IF v_estado_lote = 'VENCIDO' THEN
                IF NOT (NEW.tipo = 'AJUSTE_NEGATIVO' AND NEW.subtipo = 'BAJA_VENCIMIENTO') THEN
                    RAISE EXCEPTION 'El lote % se encuentra VENCIDO. Salida no permitida salvo baja excepcional autorizada (subtipo BAJA_VENCIMIENTO)', NEW.id_lote;
                END IF;
            END IF;

            IF v_estado_lote = 'ACTIVO' AND v_fecha_vencimiento IS NOT NULL AND v_fecha_vencimiento < CURRENT_DATE THEN
                IF NOT (NEW.tipo = 'AJUSTE_NEGATIVO' AND NEW.subtipo = 'BAJA_VENCIMIENTO') THEN
                    RAISE EXCEPTION 'El lote % ha caducado el %. Despacho bloqueado; registre baja con subtipo BAJA_VENCIMIENTO', NEW.id_lote, v_fecha_vencimiento;
                END IF;
            END IF;
        ELSIF NEW.tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN
            IF v_estado_lote = 'VENCIDO' THEN
                RAISE EXCEPTION 'No se permite reingreso de stock al lote % porque se encuentra VENCIDO', NEW.id_lote;
            END IF;
        END IF;
    ELSE
        IF NEW.id_lote IS NOT NULL THEN
            RAISE EXCEPTION 'El articulo % no maneja lotes. El campo id_lote debe ser NULL.', NEW.id_articulo;
        END IF;
    END IF;

    -- Nivel 3: Mutación atómica de STOCK general (Patrón fiel de V14)
    IF NEW.tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN
        INSERT INTO stock (id_empresa, id_articulo, id_almacen, cantidad_disponible, cantidad_reservada)
        VALUES (NEW.id_empresa, NEW.id_articulo, NEW.id_almacen, NEW.cantidad, 0)
        ON CONFLICT (id_empresa, id_articulo, id_almacen)
        DO UPDATE SET cantidad_disponible = stock.cantidad_disponible + EXCLUDED.cantidad_disponible;
    ELSE
        UPDATE stock
           SET cantidad_disponible = cantidad_disponible - NEW.cantidad
         WHERE id_empresa = NEW.id_empresa
           AND id_articulo = NEW.id_articulo
           AND id_almacen = NEW.id_almacen
           AND cantidad_disponible - NEW.cantidad >= 0;

        IF NOT FOUND THEN
            RAISE EXCEPTION 'Stock insuficiente para movimiento % (empresa %, articulo %, almacen %)',
                NEW.tipo, NEW.id_empresa, NEW.id_articulo, NEW.id_almacen;
        END IF;
    END IF;

    -- Nivel 4: Mutación atómica de STOCK_LOTE y transición de estados
    IF v_maneja_lotes = TRUE AND NEW.id_lote IS NOT NULL THEN
        IF NEW.tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN
            INSERT INTO stock_lote (id_empresa, id_lote, id_almacen, cantidad_disponible, actualizado_en)
            VALUES (NEW.id_empresa, NEW.id_lote, NEW.id_almacen, NEW.cantidad, CURRENT_TIMESTAMP)
            ON CONFLICT (id_empresa, id_lote, id_almacen)
            DO UPDATE SET cantidad_disponible = stock_lote.cantidad_disponible + EXCLUDED.cantidad_disponible,
                          actualizado_en = CURRENT_TIMESTAMP;

            IF v_estado_lote = 'AGOTADO' THEN
                UPDATE lote
                SET estado = 'ACTIVO',
                    actualizado_en = CURRENT_TIMESTAMP
                WHERE id_empresa = NEW.id_empresa
                  AND id_lote = NEW.id_lote;
            END IF;
        ELSE
            UPDATE stock_lote
               SET cantidad_disponible = cantidad_disponible - NEW.cantidad,
                   actualizado_en = CURRENT_TIMESTAMP
             WHERE id_empresa = NEW.id_empresa
               AND id_lote = NEW.id_lote
               AND id_almacen = NEW.id_almacen
               AND cantidad_disponible - NEW.cantidad >= 0;

            IF NOT FOUND THEN
                RAISE EXCEPTION 'Stock insuficiente para el lote % en el almacen %', NEW.id_lote, NEW.id_almacen;
            END IF;

            -- Saldo consolidado multialmacén
            IF NOT EXISTS (
                SELECT 1 FROM stock_lote
                WHERE id_empresa = NEW.id_empresa
                  AND id_lote = NEW.id_lote
                  AND cantidad_disponible > 0
            ) THEN
                UPDATE lote
                SET estado = 'AGOTADO',
                    actualizado_en = CURRENT_TIMESTAMP
                WHERE id_empresa = NEW.id_empresa
                  AND id_lote = NEW.id_lote
                  AND estado = 'ACTIVO';
            END IF;
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 8. TRIGGER DE INTEGRIDAD
DROP TRIGGER IF EXISTS trg_movimiento_stock ON movimiento_inventario;

CREATE TRIGGER trg_movimiento_stock
AFTER INSERT ON movimiento_inventario
FOR EACH ROW EXECUTE FUNCTION fn_aplicar_movimiento();

-- 9. PROCEDIMIENTO ALMACENADO: ACTIVACIÓN HISTÓRICA UNBATCHED
CREATE OR REPLACE PROCEDURE sp_activar_seguimiento_lotes(
    p_id_empresa BIGINT,
    p_id_articulo BIGINT,
    p_usuario VARCHAR
)
LANGUAGE plpgsql AS $$
DECLARE
    v_ya_maneja BOOLEAN;
    v_total_stock NUMERIC;
    v_id_lote_unbatched BIGINT;
    r_stock RECORD;
BEGIN
    SELECT maneja_lotes INTO v_ya_maneja
    FROM articulo
    WHERE id_empresa = p_id_empresa AND id_articulo = p_id_articulo
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Articulo % no encontrado para la empresa %', p_id_articulo, p_id_empresa;
    END IF;

    IF v_ya_maneja = TRUE THEN
        RETURN;
    END IF;

    SELECT COALESCE(SUM(cantidad_disponible), 0) INTO v_total_stock
    FROM stock
    WHERE id_empresa = p_id_empresa AND id_articulo = p_id_articulo;

    IF v_total_stock > 0 THEN
        -- Fechas en NULL (no se inventan datos históricos)
        INSERT INTO lote (
            id_empresa, id_articulo, numero_lote, fecha_fabricacion,
            fecha_vencimiento, estado, notas, creado_por
        ) VALUES (
            p_id_empresa, p_id_articulo, 'UNBATCHED', NULL,
            NULL, 'ACTIVO', 'Lote de transicion historica sin trazabilidad individual previa', p_usuario
        )
        RETURNING id_lote INTO v_id_lote_unbatched;

        FOR r_stock IN
            SELECT id_almacen, cantidad_disponible
            FROM stock
            WHERE id_empresa = p_id_empresa
              AND id_articulo = p_id_articulo
              AND cantidad_disponible > 0
            ORDER BY id_almacen ASC
            FOR UPDATE
        LOOP
            INSERT INTO stock_lote (
                id_empresa, id_lote, id_almacen, cantidad_disponible, actualizado_en
            ) VALUES (
                p_id_empresa, v_id_lote_unbatched, r_stock.id_almacen, r_stock.cantidad_disponible, CURRENT_TIMESTAMP
            );
        END LOOP;
    END IF;

    UPDATE articulo
    SET maneja_lotes = TRUE
    WHERE id_empresa = p_id_empresa AND id_articulo = p_id_articulo;
END;
$$;

-- 10. SEMILLA DE PERMISOS: BAJA DE INVENTARIO
INSERT INTO permiso (modulo, accion)
SELECT 'INVENTARIO', 'BAJA'
WHERE NOT EXISTS (
    SELECT 1 FROM permiso WHERE modulo = 'INVENTARIO' AND accion = 'BAJA'
);

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r, permiso p
WHERE r.nombre IN ('ADMINISTRADOR', 'JEFE_PRODUCCION')
  AND p.modulo = 'INVENTARIO' AND p.accion = 'BAJA'
  AND NOT EXISTS (
      SELECT 1 FROM rol_permiso rp WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );
