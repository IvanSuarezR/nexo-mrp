# 8. Producción

## 8.1 Pedidos de clientes

**Producción › Pedidos Clientes** (planes Básico o superior) lista los pedidos con su código,
cliente, fecha de emisión, fecha comprometida de entrega, líneas y estado. Filtra por cliente o por
rango de fecha comprometida; **Limpiar filtros** los quita.

**Registrar un pedido**

1. Pulsa **Nuevo pedido**.
2. En **Datos Generales del Pedido** escribe el **Cliente** y la **Fecha Comprometida de Entrega**.
   El código se genera solo si lo dejas vacío; las **Observaciones** son opcionales.
3. En **Líneas de Producto** pulsa **Agregar línea de producto**, elige el **Producto Terminado** y
   escribe la **Cantidad**. Repite por cada producto. Solo se aceptan productos terminados activos.
4. Pulsa **Guardar y Confirmar Pedido**. El pedido queda **Confirmado**: cuenta como demanda firme
   para el plan maestro.

**Estados de un pedido**

| Estado | Significado |
|---|---|
| Borrador | Pedido en preparación; no cuenta como demanda |
| Confirmado | Demanda firme: se consolida en el plan maestro |
| En producción | Ya se está fabricando |
| Completado | Entregado |
| Cancelado | Anulado; se conserva en el historial |

En cada fila: **Ver detalle del pedido**, **Editar pedido** y **Cancelar pedido** (solo en borrador
o confirmado).

## 8.2 Plan maestro de producción (MPS)

El plan maestro dice cuánto de cada producto terminado se va a producir cada semana. Es la entrada
del MRP. Está en **Producción › Demanda y MPS** (planes Intermedio o Avanzado), pestaña **Grilla
MPS**: cada fila es un producto en una semana, con su pronóstico, los pedidos firmes, el MPS final y
el ATP.

**Traer los pedidos confirmados**

1. Pulsa **Consolidar pedidos firmes**.
2. Si quieres, limita el rango con **Desde (comprometido)** y **Hasta (comprometido)**; vacío usa el
   horizonte de planificación (12 semanas desde la actual).
3. Pulsa **Consolidar**. Los pedidos confirmados se suman por producto y semana como pedidos firmes.

**Agregar o corregir un período**

1. Pulsa **Nuevo período** (o **Editar período** en una fila).
2. Elige el producto terminado, el **Año** y la **Semana** (1 a 53).
3. En **Cantidades del período** escribe el **Pronóstico** y el **MPS final** (lo que se planea
   producir).
4. Pulsa **Guardar**. **Eliminar período** borra una fila.

## 8.3 Disponible para prometer (ATP)

El ATP responde "¿cuánto puedo prometer a un cliente nuevo y para cuándo?".

1. Abre **Producción › ATP (Promesa)** o la pestaña **ATP (Promesa)** del plan maestro.
2. Elige el **Producto terminado** y, si quieres, el **Año** y el rango de semanas.
3. Pulsa **Consultar ATP**.

Verás el stock inicial, lo que entra por el plan maestro, los pedidos firmes y el ATP de cada semana.
Un ATP negativo significa que los pedidos firmes superan lo planificado (sobreventa): conviene subir
el MPS o negociar la fecha.
