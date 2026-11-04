-- Las alertas y excepciones del MRP ya guardadas pasan al formato de fecha de toda la interfaz: 28/10/2026.
UPDATE notificacion
   SET detalle = regexp_replace(detalle, '(\d{4})-(\d{2})-(\d{2})', '\3/\2/\1', 'g')
 WHERE detalle ~ '\d{4}-\d{2}-\d{2}';

UPDATE mensaje_excepcion_mrp
   SET descripcion = regexp_replace(descripcion, '(\d{4})-(\d{2})-(\d{2})', '\3/\2/\1', 'g')
 WHERE descripcion ~ '\d{4}-\d{2}-\d{2}';
