-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V11: SAAS MULTI-TENANT, RBAC GRANULAR Y TABLAS MRP SPRINT 2
-- =============================================================================

--------------------------------------------------------------------------------
-- PASO 1: CREACIÓN DE ESTRUCTURA SAAS MULTI-TENANT Y MÓDULOS SPRINT 2
--------------------------------------------------------------------------------

-- 1.1 Estructura Multi-Tenant Base (Sprint 2.5)
CREATE TABLE empresa (
    id_empresa BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_empresa VARCHAR(50) NOT NULL UNIQUE,
    razon_social VARCHAR(150) NOT NULL,
    dominio_slug VARCHAR(50) NOT NULL UNIQUE,
    tipo_rubro VARCHAR(50) NOT NULL DEFAULT 'MANUFACTURA',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE plan_suscripcion (
    id_plan BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(50) NOT NULL UNIQUE,
    max_usuarios INT NOT NULL DEFAULT 5,
    backups_automaticos BOOLEAN NOT NULL DEFAULT FALSE,
    reportes_voz_ia BOOLEAN NOT NULL DEFAULT FALSE,
    precio_mensual NUMERIC(10, 2) NOT NULL DEFAULT 0.00
);

CREATE TABLE suscripcion_empresa (
    id_suscripcion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_plan BIGINT NOT NULL REFERENCES plan_suscripcion(id_plan),
    fecha_inicio DATE NOT NULL,
    fecha_fin DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVA' CHECK (estado IN ('ACTIVA', 'SUSPENDIDA', 'VENCIDA'))
);

CREATE TABLE configuracion_ui_empresa (
    id_config_ui BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL UNIQUE REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    color_primario VARCHAR(10) NOT NULL DEFAULT '#1E40AF',
    color_secundario VARCHAR(10) NOT NULL DEFAULT '#3B82F6',
    logo_url VARCHAR(255),
    idioma_defecto VARCHAR(5) NOT NULL DEFAULT 'es',
    voz_agente VARCHAR(50) NOT NULL DEFAULT 'es-BO-Standard-A'
);

CREATE TABLE backup_empresa_registro (
    id_backup BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('AUTOMATICO', 'MANUAL')),
    archivo_url VARCHAR(255) NOT NULL,
    checksum_sha256 VARCHAR(64),
    creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 1.2 Control de Acceso Granular RBAC a 2 Niveles (Sprint 2.5)
CREATE TABLE formulario_vista (
    id_vista BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    modulo VARCHAR(50) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    ruta_angular VARCHAR(100) NOT NULL UNIQUE
);

CREATE TABLE componente_ui (
    id_componente BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_vista BIGINT NOT NULL REFERENCES formulario_vista(id_vista) ON DELETE CASCADE,
    identificador_ui VARCHAR(50) NOT NULL,
    descripcion VARCHAR(150),
    CONSTRAINT uq_vista_componente UNIQUE (id_vista, identificador_ui)
);

CREATE TABLE rol_permiso_vista (
    id_rol BIGINT NOT NULL REFERENCES rol(id_rol) ON DELETE CASCADE,
    id_vista BIGINT NOT NULL REFERENCES formulario_vista(id_vista) ON DELETE CASCADE,
    permitido BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_rol, id_vista)
);

CREATE TABLE rol_permiso_componente (
    id_rol BIGINT NOT NULL REFERENCES rol(id_rol) ON DELETE CASCADE,
    id_componente BIGINT NOT NULL REFERENCES componente_ui(id_componente) ON DELETE CASCADE,
    nivel_acceso VARCHAR(30) NOT NULL CHECK (nivel_acceso IN (
        'NINGUNO', 'SOLO_VER', 'VER_Y_CREAR', 'VER_Y_ACTUALIZAR', 'VER_CREAR_ACTUALIZAR', 'TOTAL'
    )),
    PRIMARY KEY (id_rol, id_componente)
);

-- 1.3 Bitácora Forense Inmutable / Caja Negra con Particionamiento y Partición Default
CREATE TABLE caja_negra_log (
    id_log BIGINT GENERATED ALWAYS AS IDENTITY,
    id_empresa BIGINT REFERENCES empresa(id_empresa) ON DELETE SET NULL,
    id_usuario BIGINT REFERENCES usuario(id_usuario) ON DELETE SET NULL,
    ip_origen VARCHAR(45) NOT NULL,
    tabla_afectada VARCHAR(50) NOT NULL,
    id_registro_afectado BIGINT NOT NULL,
    operacion VARCHAR(10) NOT NULL CHECK (operacion IN ('INSERT', 'UPDATE', 'DELETE')),
    datos_anteriores JSONB NULL,
    datos_nuevos JSONB NULL,
    fecha_utc TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (id_log, fecha_utc)
) PARTITION BY RANGE (fecha_utc);

-- Partición mensual activa
CREATE TABLE caja_negra_log_2026_10 PARTITION OF caja_negra_log
    FOR VALUES FROM ('2026-10-01') TO ('2026-11-01');

-- Partición por defecto para evitar fallas fuera del rango de octubre de 2026
CREATE TABLE caja_negra_log_default PARTITION OF caja_negra_log DEFAULT;

-- 1.4 Módulo de Proveedores (Catálogo de Compras)
CREATE TABLE proveedor (
    id_proveedor BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    razon_social VARCHAR(150) NOT NULL,
    contacto VARCHAR(100),
    telefono VARCHAR(50),
    email VARCHAR(150),
    lead_time_dias INT NOT NULL DEFAULT 1 CHECK (lead_time_dias >= 0),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_proveedor_empresa_razon UNIQUE (id_empresa, razon_social)
);

CREATE TABLE articulo_proveedor (
    id_articulo_proveedor BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE CASCADE,
    id_proveedor BIGINT NOT NULL REFERENCES proveedor(id_proveedor) ON DELETE CASCADE,
    precio_unitario NUMERIC(14, 4) NOT NULL DEFAULT 0.0,
    tiempo_entrega_dias INT NOT NULL CHECK (tiempo_entrega_dias >= 0),
    es_predeterminado BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_articulo_proveedor UNIQUE (id_articulo, id_proveedor)
);

-- 1.5 Módulo 3: Demanda y Plan Maestro de Producción (Sprint 2 - HU-16, HU-17, HU-18)
CREATE TABLE pedido_cliente (
    id_pedido BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    codigo_pedido VARCHAR(50) NOT NULL,
    cliente VARCHAR(150) NOT NULL,
    fecha_emision DATE NOT NULL DEFAULT CURRENT_DATE,
    fecha_comprometida DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'CONFIRMADO' CHECK (estado IN ('BORRADOR', 'CONFIRMADO', 'EN_PRODUCCION', 'COMPLETADO', 'CANCELADO')),
    CONSTRAINT uq_pedido_empresa_codigo UNIQUE (id_empresa, codigo_pedido)
);

CREATE TABLE pedido_cliente_detalle (
    id_pedido_detalle BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_pedido BIGINT NOT NULL REFERENCES pedido_cliente(id_pedido) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    cantidad NUMERIC(14, 4) NOT NULL CHECK (cantidad > 0)
);

CREATE TABLE plan_maestro_produccion (
    id_mps BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    semana_periodo INT NOT NULL CHECK (semana_periodo > 0),
    anio INT NOT NULL CHECK (anio >= 2026),
    cantidad_pronosticada NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (cantidad_pronosticada >= 0),
    cantidad_pedidos_firmes NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (cantidad_pedidos_firmes >= 0),
    cantidad_mps_final NUMERIC(14, 4) NOT NULL CHECK (cantidad_mps_final >= 0),
    disponible_para_prometer NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (disponible_para_prometer >= 0),
    CONSTRAINT uq_mps_empresa_art_periodo UNIQUE (id_empresa, id_articulo, semana_periodo, anio)
);

-- 1.6 Módulo 4: Motor de Cálculo MRP Determinista (Sprint 2 - HU-19 a HU-24, HU-37)
CREATE TABLE mrp_corrida (
    id_corrida BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    codigo VARCHAR(50) NOT NULL,
    fecha_ejecucion TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    tipo VARCHAR(20) NOT NULL DEFAULT 'OFICIAL' CHECK (tipo IN ('OFICIAL', 'SIMULACION')),
    estado VARCHAR(20) NOT NULL DEFAULT 'COMPLETADA' CHECK (estado IN ('EN_PROCESO', 'COMPLETADA', 'FALLIDA')),
    observaciones TEXT,
    CONSTRAINT uq_corrida_empresa_codigo UNIQUE (id_empresa, codigo)
);

CREATE TABLE mrp_matriz_periodo (
    id_matriz BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_corrida BIGINT NOT NULL REFERENCES mrp_corrida(id_corrida) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    periodo_semana INT NOT NULL CHECK (periodo_semana > 0),
    anio INT NOT NULL CHECK (anio >= 2026),
    necesidades_brutas NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (necesidades_brutas >= 0),
    recepciones_programadas NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (recepciones_programadas >= 0),
    inventario_proyectado NUMERIC(14, 4) NOT NULL DEFAULT 0.0,
    necesidades_netas NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (necesidades_netas >= 0),
    recepcion_ordenes_planificadas NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (recepcion_ordenes_planificadas >= 0),
    liberacion_ordenes NUMERIC(14, 4) NOT NULL DEFAULT 0.0 CHECK (liberacion_ordenes >= 0),
    CONSTRAINT uq_matriz_corrida_art_periodo UNIQUE (id_corrida, id_articulo, periodo_semana, anio)
);

CREATE TABLE orden_planificada_mrp (
    id_orden_planificada BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_corrida BIGINT NOT NULL REFERENCES mrp_corrida(id_corrida) ON DELETE CASCADE,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    tipo_orden VARCHAR(20) NOT NULL CHECK (tipo_orden IN ('COMPRA', 'PRODUCCION')),
    cantidad NUMERIC(14, 4) NOT NULL CHECK (cantidad > 0),
    fecha_requerida DATE NOT NULL,
    fecha_liberacion DATE NOT NULL,
    semana_periodo INT NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PLANIFICADA' CHECK (estado IN ('PLANIFICADA', 'LIBERADA', 'CANCELADA'))
);

CREATE TABLE mrp_pegging (
    id_pegging BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_orden_planificada BIGINT NOT NULL REFERENCES orden_planificada_mrp(id_orden_planificada) ON DELETE CASCADE,
    id_pedido_origen BIGINT NULL REFERENCES pedido_cliente(id_pedido) ON DELETE SET NULL,
    id_articulo_padre BIGINT NULL REFERENCES articulo(id_articulo) ON DELETE RESTRICT,
    cantidad_asignada NUMERIC(14, 4) NOT NULL CHECK (cantidad_asignada > 0)
);

CREATE TABLE mensaje_excepcion_mrp (
    id_mensaje BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    id_corrida BIGINT NULL REFERENCES mrp_corrida(id_corrida) ON DELETE CASCADE,
    id_articulo BIGINT NOT NULL REFERENCES articulo(id_articulo) ON DELETE CASCADE,
    tipo_excepcion VARCHAR(50) NOT NULL,
    descripcion TEXT NOT NULL,
    fecha_generacion TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    resuelto BOOLEAN NOT NULL DEFAULT FALSE
);

--------------------------------------------------------------------------------
-- PASO 2: SEMILLA DEL INQUILINO DEFAULT (PARA DATOS DEL SPRINT 1)
--------------------------------------------------------------------------------

INSERT INTO empresa (codigo_empresa, razon_social, dominio_slug, tipo_rubro)
VALUES ('DEFAULT', 'Empresa Principal Demo', 'demo', 'MANUFACTURA');

--------------------------------------------------------------------------------
-- PASO 3: ALTERACIÓN DE TABLAS EXISTENTES DEL SPRINT 1 (AGREGAR id_empresa COMO NULL)
--------------------------------------------------------------------------------

ALTER TABLE parametro_sistema ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE calendario_fabrica ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE usuario ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE usuario ADD COLUMN tipo_usuario VARCHAR(20) NOT NULL DEFAULT 'TENANT_USER' CHECK (tipo_usuario IN ('SUPER_ADMIN', 'TENANT_ADMIN', 'TENANT_USER'));
ALTER TABLE rol ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE rol ADD COLUMN es_personalizado BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE unidad_medida ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE articulo ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
ALTER TABLE parametro_planificacion ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE bom ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE bom_detalle ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE;
ALTER TABLE almacen ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
ALTER TABLE ubicacion ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
ALTER TABLE stock ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE RESTRICT;
ALTER TABLE movimiento_inventario ADD COLUMN id_empresa BIGINT NULL REFERENCES empresa(id_empresa) ON DELETE RESTRICT;

--------------------------------------------------------------------------------
-- PASO 4: MIGRACIÓN DE DATOS EXISTENTES
--------------------------------------------------------------------------------

-- Asignar el tenant DEFAULT a los datos operacionales del Sprint 1
UPDATE parametro_sistema SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE calendario_fabrica SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE usuario SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT') WHERE tipo_usuario != 'SUPER_ADMIN';
UPDATE articulo SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE parametro_planificacion SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE bom SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE bom_detalle SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE almacen SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE ubicacion SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE stock SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');
UPDATE movimiento_inventario SET id_empresa = (SELECT id_empresa FROM empresa WHERE codigo_empresa = 'DEFAULT');

-- Los roles base y unidades estándar del Sprint 1 permanecen como catálogo GLOBAL (NULL)
UPDATE rol SET id_empresa = NULL;
UPDATE unidad_medida SET id_empresa = NULL;

--------------------------------------------------------------------------------
-- PASO 5: APLICACIÓN DE RESTRICCIONES NOT NULL Y UNICIDAD MULTI-TENANT
--------------------------------------------------------------------------------

ALTER TABLE parametro_sistema ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE calendario_fabrica ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE usuario ALTER COLUMN id_empresa DROP NOT NULL; -- Permite NULL para SUPER_ADMIN
ALTER TABLE rol ALTER COLUMN id_empresa DROP NOT NULL; -- Permite NULL para roles globales
ALTER TABLE unidad_medida ALTER COLUMN id_empresa DROP NOT NULL; -- Permite NULL para unidades globales
ALTER TABLE articulo ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE parametro_planificacion ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE bom ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE bom_detalle ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE almacen ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE ubicacion ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE stock ALTER COLUMN id_empresa SET NOT NULL;
ALTER TABLE movimiento_inventario ALTER COLUMN id_empresa SET NOT NULL;

-- Ajustes de restricciones únicas por Tenant
ALTER TABLE parametro_sistema ADD CONSTRAINT uq_parametro_empresa UNIQUE (id_empresa);

ALTER TABLE calendario_fabrica DROP CONSTRAINT IF EXISTS calendario_fabrica_fecha_key;
ALTER TABLE calendario_fabrica ADD CONSTRAINT uq_calendario_empresa_fecha UNIQUE (id_empresa, fecha);

ALTER TABLE usuario DROP CONSTRAINT IF EXISTS usuario_email_key;
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_superadmin_email ON usuario(email) WHERE id_empresa IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_tenant_email ON usuario(id_empresa, email) WHERE id_empresa IS NOT NULL;

ALTER TABLE rol DROP CONSTRAINT IF EXISTS rol_nombre_key;
ALTER TABLE rol ADD CONSTRAINT uq_rol_empresa_nombre UNIQUE NULLS NOT DISTINCT (id_empresa, nombre);

ALTER TABLE unidad_medida DROP CONSTRAINT IF EXISTS unidad_medida_nombre_key;
ALTER TABLE unidad_medida DROP CONSTRAINT IF EXISTS unidad_medida_simbolo_key;
ALTER TABLE unidad_medida ADD CONSTRAINT uq_unidad_empresa_nombre UNIQUE NULLS NOT DISTINCT (id_empresa, nombre);
ALTER TABLE unidad_medida ADD CONSTRAINT uq_unidad_empresa_simbolo UNIQUE NULLS NOT DISTINCT (id_empresa, simbolo);

ALTER TABLE articulo DROP CONSTRAINT IF EXISTS articulo_codigo_key;
ALTER TABLE articulo ADD CONSTRAINT uq_articulo_empresa_codigo UNIQUE (id_empresa, codigo);

ALTER TABLE almacen DROP CONSTRAINT IF EXISTS almacen_nombre_key;
ALTER TABLE almacen ADD CONSTRAINT uq_almacen_empresa_nombre UNIQUE (id_empresa, nombre);

ALTER TABLE stock DROP CONSTRAINT IF EXISTS uq_articulo_almacen;
ALTER TABLE stock ADD CONSTRAINT uq_stock_empresa_articulo_almacen UNIQUE (id_empresa, id_articulo, id_almacen);

--------------------------------------------------------------------------------
-- PASO 6: BITÁCORA FORENSE INMUTABLE (TRIGGER COMPATIBLE CON PARTICIONAMIENTO)
--------------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_bloquear_modificacion_caja_negra()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Operación denegada: La tabla caja_negra_log es inmutable y de solo inserción (Append-Only).';
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_no_update_delete_caja_negra
AFTER UPDATE OR DELETE ON caja_negra_log
FOR EACH ROW EXECUTE FUNCTION fn_bloquear_modificacion_caja_negra();

--------------------------------------------------------------------------------
-- PASO 7: INTEGRIDAD TRANSACCIONAL MULTI-TENANT DE STOCK (REESCRITURA V5)
--------------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_aplicar_movimiento() RETURNS trigger AS $$
BEGIN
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
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

--------------------------------------------------------------------------------
-- PASO 8: ÍNDICES DE RENDIMIENTO EXHAUSTIVOS
--------------------------------------------------------------------------------

CREATE INDEX IF NOT EXISTS idx_usuario_empresa ON usuario(id_empresa);
CREATE INDEX IF NOT EXISTS idx_caja_negra_empresa_fecha ON caja_negra_log(id_empresa, fecha_utc DESC);
CREATE INDEX IF NOT EXISTS idx_articulo_empresa_codigo ON articulo(id_empresa, codigo);
CREATE INDEX IF NOT EXISTS idx_articulo_low_level ON articulo(low_level_code);
CREATE INDEX IF NOT EXISTS idx_param_plan_empresa ON parametro_planificacion(id_empresa);
CREATE INDEX IF NOT EXISTS idx_bom_empresa ON bom(id_empresa);
CREATE INDEX IF NOT EXISTS idx_bom_detalle_empresa ON bom_detalle(id_empresa);
CREATE INDEX IF NOT EXISTS idx_almacen_empresa ON almacen(id_empresa);
CREATE INDEX IF NOT EXISTS idx_ubicacion_empresa ON ubicacion(id_empresa);
CREATE INDEX IF NOT EXISTS idx_stock_empresa_art_alm ON stock(id_empresa, id_articulo, id_almacen);
CREATE INDEX IF NOT EXISTS idx_movimiento_empresa_fecha ON movimiento_inventario(id_empresa, fecha DESC);
CREATE INDEX IF NOT EXISTS idx_proveedor_empresa ON proveedor(id_empresa);
CREATE INDEX IF NOT EXISTS idx_articulo_prov_art ON articulo_proveedor(id_articulo);
CREATE INDEX IF NOT EXISTS idx_pedido_empresa_fecha ON pedido_cliente(id_empresa, fecha_comprometida);
CREATE INDEX IF NOT EXISTS idx_pedido_detalle_pedido ON pedido_cliente_detalle(id_pedido);
CREATE INDEX IF NOT EXISTS idx_mps_empresa_periodo ON plan_maestro_produccion(id_empresa, anio, semana_periodo);
CREATE INDEX IF NOT EXISTS idx_corrida_empresa_fecha ON mrp_corrida(id_empresa, fecha_ejecucion DESC);
CREATE INDEX IF NOT EXISTS idx_matriz_corrida_art ON mrp_matriz_periodo(id_corrida, id_articulo);
CREATE INDEX IF NOT EXISTS idx_orden_plan_corrida_estado ON orden_planificada_mrp(id_corrida, estado);
CREATE INDEX IF NOT EXISTS idx_orden_plan_empresa_estado ON orden_planificada_mrp(id_empresa, estado);
CREATE INDEX IF NOT EXISTS idx_pegging_orden ON mrp_pegging(id_orden_planificada);
CREATE INDEX IF NOT EXISTS idx_excepcion_empresa_resuelto ON mensaje_excepcion_mrp(id_empresa, resuelto);

--------------------------------------------------------------------------------
-- PASO 9: ROW-LEVEL SECURITY (RLS) - PREPARADO PARA SPRINT 2.5
-- NOTA DE OPERABILIDAD: Se mantienen comentadas las directivas FORCE RLS y
-- ENABLE RLS de forma transicional para no bloquear el backend actual.
-- Se activarán una vez implementado el TenantInterceptor en Spring Boot.
--------------------------------------------------------------------------------

-- ALTER TABLE articulo ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE articulo FORCE ROW LEVEL SECURITY;

-- ALTER TABLE stock ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE stock FORCE ROW LEVEL SECURITY;

-- ALTER TABLE movimiento_inventario ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE movimiento_inventario FORCE ROW LEVEL SECURITY;

-- ALTER TABLE pedido_cliente ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE pedido_cliente FORCE ROW LEVEL SECURITY;

-- ALTER TABLE caja_negra_log ENABLE ROW LEVEL SECURITY;
-- ALTER TABLE caja_negra_log FORCE ROW LEVEL SECURITY;

-- Políticas Fail-Closed preparadas:
-- CREATE POLICY policy_tenant_isolation ON articulo FOR ALL 
-- USING (id_empresa = NULLIF(current_setting('app.current_tenant_id', true), '')::BIGINT OR current_setting('app.is_super_admin', true) = 'true');

-- CREATE POLICY policy_tenant_isolation ON stock FOR ALL 
-- USING (id_empresa = NULLIF(current_setting('app.current_tenant_id', true), '')::BIGINT OR current_setting('app.is_super_admin', true) = 'true');

-- CREATE POLICY policy_tenant_isolation ON movimiento_inventario FOR ALL 
-- USING (id_empresa = NULLIF(current_setting('app.current_tenant_id', true), '')::BIGINT OR current_setting('app.is_super_admin', true) = 'true');

-- CREATE POLICY policy_tenant_isolation ON pedido_cliente FOR ALL 
-- USING (id_empresa = NULLIF(current_setting('app.current_tenant_id', true), '')::BIGINT OR current_setting('app.is_super_admin', true) = 'true');

-- CREATE POLICY policy_tenant_isolation ON caja_negra_log FOR ALL 
-- USING (id_empresa = NULLIF(current_setting('app.current_tenant_id', true), '')::BIGINT OR current_setting('app.is_super_admin', true) = 'true');

--------------------------------------------------------------------------------
-- PASO 10: DATOS SEMILLA ADICIONALES (SOLO LO NO EXISTENTE EN SPRINT 1)
--------------------------------------------------------------------------------

-- Rol de Super Administrador (los 5 roles base ya existían en el Sprint 1)
INSERT INTO rol (id_empresa, nombre, es_personalizado) VALUES 
    (NULL, 'SUPER_ADMIN', FALSE);

-- Planes de suscripción comercial
INSERT INTO plan_suscripcion (nombre, max_usuarios, backups_automaticos, reportes_voz_ia, precio_mensual) VALUES
    ('BASICO', 5, FALSE, FALSE, 49.00),
    ('PROFESIONAL', 20, TRUE, FALSE, 149.00),
    ('ENTERPRISE', 100, TRUE, TRUE, 349.00);

-- Super Administrador raíz de la plataforma SaaS (password: Admin123!)
INSERT INTO usuario (id_empresa, nombre, apellido, email, password_hash, tipo_usuario, activo) VALUES
    (NULL, 'Super', 'Admin', 'superadmin@nexomrp.com', '$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm', 'SUPER_ADMIN', TRUE);

-- Asignación de rol al Super Administrador
INSERT INTO usuario_rol (id_usuario, id_rol)
SELECT u.id_usuario, r.id_rol
  FROM usuario u, rol r
 WHERE u.email = 'superadmin@nexomrp.com'
   AND r.nombre = 'SUPER_ADMIN';
