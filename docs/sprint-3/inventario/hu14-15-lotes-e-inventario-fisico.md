# HU-14 y HU-15 — Lotes y vencimientos, inventario físico y conciliación

Rama `feature/sp3-hu26-29-compras` (commits de HU-14 y HU-15). Migraciones `V55__lotes_y_vencimientos.sql` y
`V56__inventario_fisico.sql`. Pantallas **Inventarios › Saldos de inventario** (pestaña **Lotes y vencimientos**) e
**Inventarios › Inventario físico** (`/inventario/fisico`).

## HU-14 Lotes y vencimientos

Para alimentos, químicos o pinturas: un artículo puede marcarse **Se controla por lote y vencimiento** en su ficha.

- **Entradas**: piden el lote (y el vencimiento, si tiene). En la recepción de compras y en el movimiento manual.
- **Salidas** (manuales, de producción): salen primero del lote que vence antes (FEFO). En un movimiento manual se puede elegir
  el lote; vacío, sale el que vence primero.
- **Saldos**: la pestaña **Lotes y vencimientos** lista cada lote con saldo, su almacén y su vencimiento; el filtro
  **Solo vencidos o por vencer en 30 días** deja lo urgente. El Kárdex muestra el lote de cada movimiento.
- **Alerta**: una tarea revisa cada hora (`app.lotes.cron`) los lotes que vencen en 30 días y avisa *Lote por vencer* una vez por
  lote (y otra vez si llega a vencer), a quien ve notificaciones e inventario; el aviso abre la pestaña de lotes.

Tabla `lote_stock` (saldo por artículo, almacén y lote); columnas `articulo.controla_lote` y `movimiento_inventario.lote` /
`fecha_vencimiento`. API: `GET /api/lotes` y `GET /api/lotes/por-vencer` (`INVENTARIO_CONSULTAR`).

## HU-15 Inventario físico y conciliación

Contar lo que hay y ajustar el sistema a lo contado, con aprobación.

1. **Nueva toma**: se elige el almacén; se guarda el saldo de cada artículo en ese momento. Solo puede haber una toma abierta por
   almacén.
2. **Guardar conteo**: se anota lo contado (se puede guardar varias veces). La pantalla muestra la diferencia.
3. **Aprobar ajuste** (permiso `INVENTARIO_AJUSTAR`, solo Administrador): por cada diferencia se registra un **Ajuste (+)** o
   **Ajuste (−)** con origen *Inventario físico* y la toma como referencia. El ajuste se calcula contra el saldo de hoy: si hubo
   movimientos desde que se abrió la toma, la columna **Hoy** ya los incluye. Lo que no se cuenta no se ajusta.
4. **Anular toma** la descarta sin ajustar nada.

Tablas `toma_inventario` y `toma_inventario_linea`. API `/api/inventario-fisico`: consultar con `INVENTARIO_CONSULTAR`, abrir y
contar con `INVENTARIO_CREAR`, aprobar con `INVENTARIO_AJUSTAR`, anular con cualquiera de los dos.

## Pruebas y verificación

- `TomaInventarioIntegrationTest`: toma con conteo, diferencias, aprobación con ajustes positivos y negativos, una toma abierta por
  almacén, permisos. Las pruebas de compras cubren las entradas con lote; las de producción, la salida FEFO.
- En pantalla y en el celular: el barniz (MP-BAR-001) se marcó con lote y se recibió desde la app con el lote B-2611-07 y
  vencimiento 19/05/2027. La pantalla **Inventario físico** se revisó en español y en inglés.
