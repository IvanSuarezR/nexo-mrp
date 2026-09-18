CREATE TABLE articles (
    id UUID PRIMARY KEY,
    sku VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    unit VARCHAR(40),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    safety_stock NUMERIC(19,4) NOT NULL DEFAULT 0,
    reorder_point NUMERIC(19,4) NOT NULL DEFAULT 0,
    minimum_lot NUMERIC(19,4) NOT NULL DEFAULT 0,
    lot_multiple NUMERIC(19,4) NOT NULL DEFAULT 1,
    lot_sizing_policy VARCHAR(40) NOT NULL DEFAULT 'LOT_FOR_LOT',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_articles_lot_sizing_policy CHECK (
        lot_sizing_policy IN ('LOT_FOR_LOT', 'FIXED_QUANTITY')
    )
);

CREATE TABLE warehouses (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    address VARCHAR(200),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE inventory_movements (
    id UUID PRIMARY KEY,
    article_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    movement_type VARCHAR(20) NOT NULL,
    quantity NUMERIC(19,4) NOT NULL,
    unit_cost NUMERIC(19,4),
    movement_date DATE NOT NULL,
    reference_code VARCHAR(80),
    notes VARCHAR(255),
    balance_after_movement NUMERIC(19,4),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_inventory_movements_article FOREIGN KEY (article_id) REFERENCES articles(id),
    CONSTRAINT fk_inventory_movements_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouses(id),
    CONSTRAINT ck_inventory_movements_type CHECK (
        movement_type IN ('ENTRY', 'OUTPUT', 'ADJUSTMENT')
    )
);

CREATE INDEX idx_inventory_movements_article_warehouse_date
    ON inventory_movements (article_id, warehouse_id, movement_date);

CREATE INDEX idx_inventory_movements_movement_date
    ON inventory_movements (movement_date);
