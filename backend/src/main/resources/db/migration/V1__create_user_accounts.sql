CREATE TABLE user_accounts (
    id UUID PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(180) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(40) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_user_accounts_email UNIQUE (email),
    CONSTRAINT ck_user_accounts_role CHECK (
        role IN ('ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'ALMACENERO', 'JEFE_PRODUCCION')
    )
);

CREATE INDEX idx_user_accounts_enabled ON user_accounts (enabled);

