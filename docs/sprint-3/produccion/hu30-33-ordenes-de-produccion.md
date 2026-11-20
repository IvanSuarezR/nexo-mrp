# HU-30 a HU-33 — Órdenes de producción, liberación, cierre y mermas

Rama `feature/sp3-hu30-33-ordenes-produccion` (HU-30 a HU-33). Migraciones
`V47__ordenes_de_produccion.sql` y `V58__consumo_real_produccion.sql`. Pantalla **Producción › Órdenes de producción**
(`/produccion/ordenes`).

## Qué resuelve

El MRP sugería qué fabricar, pero la fabricación no descontaba los componentes ni sumaba el terminado: había que registrar
salidas y entradas a mano. La orden de producción hace las dos cosas en una sola operación y deja la trazabilidad.

```text
Planificada → Liberada → En proceso (cierres parciales) → Cerrada
     ↘ Anulada (antes de producir)
```

| HU | Qué se entrega |
|---|---|
| HU-30 Generación | **Nueva orden** (producto fabricado con BOM activa, cantidad, fechas, almacén de componentes y de destino) o **Generar desde el MRP**: elige órdenes planificadas de producción de la corrida oficial vigente que todavía no tienen orden; quedan liberadas en el MRP. Código `OP-AAAA-NNNN`. |
| HU-31 Liberación | **Revisar y liberar** calcula, con la versión de BOM vigente, cuánto de cada componente hace falta y cuánto hay. Si alcanza, la libera; si no, muestra qué falta y no la libera. |
| HU-32 Cierre | **Registrar producción**: cantidad producida y, por componente, lo que realmente salió (viene con lo teórico). En una sola transacción salen los componentes (por el lote que vence primero) y entra el terminado, con origen *Producción* y la orden como referencia en el Kárdex. Cierre parcial: queda *En proceso*; **Cerrar la orden aunque falte producir** la cierra con lo hecho. **Anular** solo antes de producir. |
| HU-33 Mermas | Lo consumido se guarda por componente. **Merma real vs. teórica** compara, por artículo y período, la merma de la BOM con la real; un desvío positivo es material que se pierde de más. |

## Reglas

- Componentes de un almacén elegido o de **Cualquier almacén con stock** (primero el que tiene más, y dentro de cada almacén, el lote
  que vence primero). Esta opción existe porque en la demo los componentes están repartidos en varios almacenes.
- La entrega no puede ser antes del inicio; la cantidad es mayor que cero; solo se fabrican artículos activos de origen
  *Fabricado* con BOM activa.
- Solo se registra producción de una orden *Liberada* o *En proceso*, y nunca más de lo que falta producir. El consumo real solo
  admite componentes de la BOM; si falta stock de un componente, el cierre no se registra.
- Anular una orden *En proceso* la cierra con lo ya producido (*Cerrada sin completar*): anularla escondería lo que ya entró al
  almacén.

## Datos

| Tabla | Para qué |
|---|---|
| `orden_produccion` | Producto, cantidades planificada y producida, estado, fechas, almacenes, BOM usada, orden planificada de origen, quién liberó y cerró |
| `orden_produccion_consumo` (V58) | Consumo real por componente y cierre, con la cantidad teórica |
| `movimiento_inventario.origen` / `referencia` | `PRODUCCION` y el código de la orden |

Permisos nuevos: `PRODUCCION_CONSULTAR`, `PRODUCCION_CREAR`, `PRODUCCION_LIBERAR`, `PRODUCCION_CERRAR`. Roles base: Administrador y
Jefe de producción todos; Planificador consultar y crear; Almacenero consultar. Módulo del plan `PRODUCCION_BASICA`.

## API (`/api/produccion`)

| Método y ruta | Permiso |
|---|---|
| `GET /ordenes`, `GET /ordenes/{id}`, `GET /opciones`, `GET /ordenes/{id}/disponibilidad` | `PRODUCCION_CONSULTAR` |
| `POST /ordenes`, `GET /candidatas-mrp`, `POST /ordenes/desde-mrp` | `PRODUCCION_CREAR` |
| `POST /ordenes/{id}/liberar` | `PRODUCCION_LIBERAR` |
| `POST /ordenes/{id}/cierres`, `POST /ordenes/{id}/anular` | `PRODUCCION_CERRAR` |
| `GET /mermas` | `PRODUCCION_CONSULTAR` o `REPORTES_CONSULTAR` |

## Pruebas y verificación

- `ProduccionIntegrationTest`: desde el MRP, liberación con y sin faltantes, cierre parcial y total, anulación, lotes FEFO,
  cualquier almacén, Kárdex y mermas.
- En pantalla (local): el jefe de producción generó OP-2026-0001 y OP-2026-0002 desde el MRP; **Revisar y liberar** mostró los
  faltantes de una y liberó la otra.
