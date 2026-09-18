-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V5: TRIGGER TRANSACCIONAL DE STOCK (EXCLUSIVO POSTGRESQL)
-- =============================================================================

CREATE OR REPLACE FUNCTION fn_aplicar_movimiento() RETURNS trigger AS $$
BEGIN
    IF NEW.tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN
        INSERT INTO stock (id_articulo, id_almacen, cantidad_disponible, cantidad_reservada)
        VALUES (NEW.id_articulo, NEW.id_almacen, NEW.cantidad, 0)
        ON CONFLICT (id_articulo, id_almacen)
        DO UPDATE SET cantidad_disponible = stock.cantidad_disponible + EXCLUDED.cantidad_disponible;
    ELSE
        UPDATE stock
           SET cantidad_disponible = cantidad_disponible - NEW.cantidad
         WHERE id_articulo = NEW.id_articulo
           AND id_almacen = NEW.id_almacen
           AND cantidad_disponible - NEW.cantidad >= 0;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Stock insuficiente para movimiento % (articulo %, almacen %)',
                NEW.tipo, NEW.id_articulo, NEW.id_almacen;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_movimiento_stock
AFTER INSERT ON movimiento_inventario
FOR EACH ROW EXECUTE FUNCTION fn_aplicar_movimiento();
