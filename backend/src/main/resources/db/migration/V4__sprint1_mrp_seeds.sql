-- =============================================================================
-- SISTEMA MRP - MIGRACIÓN V4: DATOS SEMILLA MRP (HU-04 -> HU-13)
-- =============================================================================

INSERT INTO parametro_sistema (horizonte_semanas, unidad_tiempo_defecto, moneda) 
VALUES (12, 'SEMANA', 'BOB');

INSERT INTO unidad_medida (nombre, simbolo) VALUES 
('Unidad', 'und'),
('Kilogramo', 'kg'),
('Metro', 'm'),
('Litro', 'L');

INSERT INTO almacen (nombre) VALUES ('Almacén Central Planta');
