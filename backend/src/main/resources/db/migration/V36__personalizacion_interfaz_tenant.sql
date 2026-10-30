-- V36: personalización de interfaz por empresa (renumerada desde la V15 de la rama Martinez).
CREATE TABLE tenant_ui_config (
    id_config_ui BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id_empresa BIGINT NOT NULL UNIQUE,
    color_primario VARCHAR(7) NOT NULL DEFAULT '#2563EB',
    color_secundario VARCHAR(7) NOT NULL DEFAULT '#0F172A',
    color_acento VARCHAR(7) NOT NULL DEFAULT '#F59E0B',
    modo_tema VARCHAR(10) NOT NULL DEFAULT 'CLARO',
    logo BYTEA,
    logo_mime_type VARCHAR(20),
    idioma_defecto VARCHAR(5) NOT NULL DEFAULT 'es',
    posicion_menu VARCHAR(10) NOT NULL DEFAULT 'LATERAL',
    menu_colapsado BOOLEAN NOT NULL DEFAULT FALSE,
    items_menu JSONB NOT NULL DEFAULT '{}'::jsonb,
    actualizado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_por BIGINT,
    actualizado_ip VARCHAR(45),
    CONSTRAINT fk_tenant_ui_config_empresa
        FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa) ON DELETE CASCADE,
    CONSTRAINT fk_tenant_ui_config_usuario
        FOREIGN KEY (actualizado_por) REFERENCES usuario(id_usuario) ON DELETE SET NULL,
    CONSTRAINT ck_tenant_ui_config_colores
        CHECK (
            color_primario ~ '^#[0-9A-Fa-f]{6}$'
            AND color_secundario ~ '^#[0-9A-Fa-f]{6}$'
            AND color_acento ~ '^#[0-9A-Fa-f]{6}$'
        ),
    CONSTRAINT ck_tenant_ui_config_modo
        CHECK (modo_tema IN ('CLARO', 'OSCURO')),
    CONSTRAINT ck_tenant_ui_config_logo_tipo
        CHECK (logo_mime_type IS NULL OR logo_mime_type IN ('image/png', 'image/jpeg', 'image/svg+xml')),
    CONSTRAINT ck_tenant_ui_config_logo_tamano
        CHECK (logo IS NULL OR octet_length(logo) <= 2097152),
    CONSTRAINT ck_tenant_ui_config_idioma
        CHECK (idioma_defecto IN ('es', 'en')),
    CONSTRAINT ck_tenant_ui_config_posicion_menu
        CHECK (posicion_menu IN ('LATERAL', 'SUPERIOR')),
    CONSTRAINT ck_tenant_ui_config_items_menu
        CHECK (jsonb_typeof(items_menu) = 'object')
);
