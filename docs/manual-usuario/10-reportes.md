# 10. Reportes

**Informes › Reportes** (planes Intermedio o Avanzado, con permiso de consultar reportes) tiene
cuatro niveles en pestañas: **1. Catálogo de Reportes**, **2. Consultas QBE**, **3. Tablero BI** y,
con el plan Avanzado, **4. Asistente por voz**.

## 10.1 Catálogo de reportes

Reportes definidos, cada uno con sus filtros:

| Reporte | Para qué sirve |
|---|---|
| Inventario Proyectado MRP | Evolución semana a semana del inventario de una corrida MRP |
| Faltantes Críticos & Quiebres | Qué artículos se quedarían sin stock, en qué semana, cuánto falta y si se compra o se fabrica |
| Catálogo de Artículos Valorizado ABC | Artículos con su clase ABC y su valor |
| Kárdex de Movimientos | Entradas, salidas y ajustes con su trazabilidad |
| Programa Maestro de Producción (MPS) | El plan maestro y su cumplimiento |
| Cartera de Pedidos de Clientes | Los compromisos con los clientes y su estado |

1. Elige el reporte.
2. Ajusta los filtros (por ejemplo, la **Ejecución MRP**, la **Clase ABC** o un texto en **Buscar
   SKU / nombre**) y pulsa **Consultar**.
3. Descarga el resultado con **Excel** o **PDF**.

> Los reportes del MRP necesitan al menos una corrida completada ([9.2](09-mrp.md#92-ejecutar-el-mrp)).

## 10.2 Consultas QBE

QBE (consulta por ejemplo) arma una consulta a partir de lo que quieres ver.

1. Abre **2. Consultas QBE**.
2. Escribe lo que buscas, por ejemplo "Artículos fabricados clase A con lead time mayor a 3 días", y
   pulsa **Consultar**. También puedes pulsar un ejemplo, o el micrófono **Dictar por voz** (en
   Chrome o Edge) y decirlo.
3. NexoMRP muestra la entidad consultada y los criterios que entendió, con el resultado.
4. Para afinar, pulsa **Ajustar Filtros Manualmente**: elige la entidad, agrega condiciones
   (contiene, igual a, diferente de, mayor que, menor que) y pulsa **Consultar**.
5. **Exportar CSV** descarga el resultado y **Visualizar en Tablero BI** lo grafica.

## 10.3 Tablero BI

**3. Tablero BI** grafica la consulta activa: registros analizados, total de la métrica, promedio por
grupo y categoría predominante. Elige el **Tipo de Visualización** (barras, circular o tendencia).
**Editar Filtros en QBE** vuelve a la consulta y **Actualizar BI** recalcula.

## 10.4 Asistente por voz (plan Avanzado)

1. Abre **4. Asistente por voz**. Al entrar muestra un resumen del estado del inventario.
2. Pulsa **Hablar** y haz tu pregunta en voz alta (Chrome o Edge), o escríbela y pulsa
   **Preguntar**. También puedes usar las **Consultas rápidas**: quiebres de stock, valorización de
   inventario, pedidos de clientes y plan maestro.
3. La respuesta llega en texto y, cuando corresponde, con una tabla. **Escuchar** la lee en voz alta.

Ejemplos: "¿Qué artículos tienen quiebre de stock?", "¿Cuánto vale mi inventario?", "¿Qué pedidos
están pendientes de entrega?".
