# 7. Inventario

## 7.1 Almacenes y ubicaciones

**Inventarios › Almacenes** lista los almacenes de tu empresa con su estado. El plan limita cuántos
almacenes puedes tener ([2.1](02-registro-y-plan.md#21-planes)).

**Crear un almacén**

1. Pulsa **Nuevo almacén**.
2. Escribe el **Nombre del almacén** (por ejemplo, Almacén Central de Materia Prima).
3. Pulsa **Guardar**.

**Ubicaciones** (pasillos, estantes, zonas)

1. En la fila del almacén pulsa **Ubicaciones**.
2. Escribe el nombre de la ubicación (por ejemplo, Pasillo A - Estante 3) y pulsa **Agregar**.
3. Con **Editar ubicación** cambias el nombre y con **Eliminar ubicación** la quitas.

**Editar** cambia el nombre del almacén y **Desactivar** lo retira de los movimientos nuevos.

## 7.2 Registrar un movimiento

Todo cambio de existencias se registra como movimiento: así queda la trazabilidad en el kárdex.

1. Abre **Inventarios › Saldos de inventario** y pulsa **Registrar nuevo movimiento**. (Desde una
   fila, **Registrar movimiento** abre el formulario con ese artículo y almacén ya elegidos.)
2. Elige el **Tipo de movimiento**:
   - **Entrada**: llega mercadería (una compra, una devolución).
   - **Salida**: sale mercadería (consumo de producción, despacho).
   - **Ajuste (+)** y **Ajuste (−)**: corrigen diferencias de un conteo físico.
3. Elige el **Artículo**, el **Almacén** y, si quieres, la **Ubicación**.
4. Escribe la **Cantidad** y el **Motivo** (por ejemplo, "Recepción de la compra 102").
5. Pulsa **Registrar**. En salidas y ajustes negativos NexoMRP muestra el saldo que quedará y pide
   confirmar; no deja sacar más de lo disponible.

Si el artículo queda en su punto de reorden o debajo, NexoMRP envía una alerta de stock bajo
([1.7](01-primeros-pasos.md#17-notificaciones-y-alertas)).

En el celular, el mismo registro se hace escaneando la etiqueta del artículo
([11.4](11-app-movil.md#114-registrar-un-movimiento)).

## 7.3 Saldos de inventario

**Inventarios › Saldos de inventario** muestra, por artículo y almacén, la **cantidad disponible** y
la **cantidad reservada**. Filtra por almacén con **Filtrar por almacén** o busca por código o
descripción. **Recargar saldos** vuelve a consultar.

**Lotes y vencimientos**

Un artículo marcado **Se controla por lote y vencimiento** en su ficha (alimentos, químicos, pinturas)
pide el **Lote** en cada entrada (y la fecha de vencimiento, si tiene). Las salidas toman primero el lote
que vence antes; en un movimiento manual puedes elegir otro, o dejarlo vacío para que salga el que vence
primero.

La pestaña **Lotes y vencimientos** de esta pantalla lista cada lote con saldo, su almacén y su
vencimiento. **Solo vencidos o por vencer en 30 días** deja lo urgente. NexoMRP avisa una vez por lote
cuando le faltan 30 días para vencer, y otra si llega a vencer.

## 7.4 Kárdex

El kárdex es el historial de movimientos de un artículo.

1. En la fila del artículo pulsa **Ver Kardex**.
2. Elige el almacén (o todos) y el rango de fechas (por defecto, los últimos 30 días) y pulsa
   **Aplicar**.
3. Revisa cada movimiento con su fecha y hora, tipo, ubicación, cantidad, saldo acumulado, motivo y
   usuario. Al pie están los totales de entradas, de salidas y el saldo del período.
4. **Exportar CSV** descarga el historial; **+ Registrar movimiento** registra uno nuevo.

## 7.5 Inventario físico

**Inventarios › Inventario físico** sirve para contar lo que hay en un almacén y ajustar el sistema a lo
contado, con aprobación.

1. Pulsa **Nueva toma**, elige el almacén y pulsa **Abrir toma**. NexoMRP guarda el saldo de cada artículo en ese
   momento. Solo puede haber una toma abierta por almacén.
2. Cuenta y anota lo **Contado** de cada artículo; pulsa **Guardar conteo** (puedes guardar varias veces).
   La columna **Diferencia** muestra lo que no cuadra.
3. Quien tiene permiso de ajustar (el Administrador) pulsa **Aprobar ajuste**: cada diferencia se registra
   como **Ajuste (+)** o **Ajuste (−)**, con origen *Inventario físico* en el Kárdex. El ajuste se calcula
   contra el saldo de hoy (columna **Hoy**), así que los movimientos posteriores a la apertura ya cuentan.
   Lo que no se cuenta no se ajusta.
4. **Anular toma** la descarta sin ajustar nada.

