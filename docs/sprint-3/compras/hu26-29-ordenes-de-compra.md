# HU-26 a HU-29 — Órdenes de compra, aprobación, recepción y evaluación de proveedores

Rama `feature/sp3-hu26-29-compras`. Migraciones `V50__ordenes_de_compra.sql` y `V53__recepcion_de_compras.sql`.
Pantalla **Compras › Órdenes de compra** (`/compras/ordenes`); en el celular, **Recibir compras** ([HU-45](../movil/hu45-46-recepcion-y-push.md)).

## Qué resuelve

Antes el MRP sugería qué comprar, pero la compra se hacía fuera del sistema: la mercadería entraba como una "Entrada" manual,
sin saber de qué proveedor ni de qué pedido. Ahora la compra es un documento con su ciclo completo:

```text
Borrador → Por aprobar → Aprobada → Recibida en parte → Recibida
                      ↘ Rechazada (vuelve a borrador para corregir)      Cancelada (antes de recibir)
```

| HU | Qué se entrega |
|---|---|
| HU-26 Generación | Orden a mano (proveedor, artículos, cantidades y precio) o **Generar desde el MRP**: las órdenes planificadas de compra de la corrida oficial vigente se agrupan por el proveedor predeterminado de cada artículo, con su precio. Las convertidas quedan liberadas en el MRP. PDF de la orden. |
| HU-28 Aprobación | **Enviar a aprobar** la deja en *Por aprobar*; quien tiene `COMPRAS_APROBAR` la **aprueba** o la **rechaza** con motivo. Quien envía no ve el botón de aprobar si no tiene el permiso. Al enviarla llega el aviso *Compra por aprobar* (lista de alertas y push). |
| HU-27 Recepción | **Recibir**: almacén que recibe, cantidad por línea (viene con lo pendiente), y lote y vencimiento solo en los artículos que se controlan por lote. Crea una recepción `RC-AAAA-NNNN` y una entrada al almacén por línea con origen *Recepción de compra* y la orden como referencia (se ve en el Kárdex). La orden pasa a *Recibida en parte* o *Recibida*. |
| HU-29 Evaluación | Pestaña **Evaluación de proveedores** y la ficha de cada proveedor: puntaje de 0 a 100, la mitad por entregar a tiempo y la mitad por entregar lo pedido. Cuenta las órdenes con recepciones y las aprobadas cuya fecha ya pasó. Clase A desde 90, B desde 75, C el resto. |

## Reglas

- Cada línea es un artículo distinto con cantidad mayor que cero; la entrega no puede ser antes de hoy.
- Solo se edita una orden en *Borrador*; solo se recibe una *Aprobada* o *Recibida en parte*; no se recibe más de lo pendiente.
- La fecha de recepción no puede ser futura. Un artículo con lote exige el lote al recibir (HU-14).
- La moneda es la de **Configuración** (BOB por defecto); el total de la orden es la suma de cantidad × precio.
- Los plazos reales (aprobación → recepción) alimentan la detección de anomalías de proveedores ([HU-36](../ia/hu24-34-36-ia-y-simulacion.md)).

## Datos

| Tabla | Para qué |
|---|---|
| `orden_compra`, `orden_compra_linea` | Orden con proveedor, estado, fechas, quién la creó, envió y aprobó; líneas con cantidad, precio, recibido y la orden planificada de origen |
| `recepcion_compra`, `recepcion_compra_linea` | Cada llegada: almacén, fecha, quién recibió; por línea, cantidad, lote y vencimiento |
| `movimiento_inventario.origen` / `referencia` | `RECEPCION_COMPRA` y el código de la orden (V47 agregó las columnas) |

Permisos nuevos: `COMPRAS_CONSULTAR`, `COMPRAS_CREAR`, `COMPRAS_APROBAR`, `COMPRAS_RECIBIR`. Roles base: Administrador todos;
Comprador consultar, crear y recibir; Almacenero y Planificador consultar; Almacenero recibir. El plan exige el módulo
`PROVEEDORES` (`/api/compras/**`).

## API (`/api/compras`)

| Método y ruta | Permiso |
|---|---|
| `GET /ordenes`, `GET /ordenes/{id}`, `GET /ordenes/{id}/pdf` | `COMPRAS_CONSULTAR` (el detalle también con `COMPRAS_RECIBIR`) |
| `POST /ordenes`, `PUT /ordenes/{id}`, `POST /ordenes/{id}/enviar`, `POST /ordenes/{id}/cancelar` | `COMPRAS_CREAR` |
| `GET /candidatas-mrp`, `POST /ordenes/desde-mrp`, `GET /proveedores/{id}/precios` | `COMPRAS_CREAR` |
| `POST /ordenes/{id}/aprobar`, `POST /ordenes/{id}/rechazar` | `COMPRAS_APROBAR` |
| `GET /por-recibir`, `POST /ordenes/{id}/recepciones` | `COMPRAS_RECIBIR` |
| `GET /opciones` | `COMPRAS_CONSULTAR` o `COMPRAS_RECIBIR` |
| `GET /evaluacion-proveedores` | `COMPRAS_CONSULTAR` o `PROVEEDORES_CONSULTAR` |

La línea de una orden indica `controlaLote`, para que la web y el celular pidan lote solo donde hace falta.

## Pruebas y verificación

- `ComprasIntegrationTest`: ciclo completo, rechazo y corrección, recepción parcial y total con lote, saldo y Kárdex, permisos,
  evaluación, generación desde el MRP.
- En pantalla (local, Muebles Chiquitanos): la compradora generó **OC-2026-0001** desde el MRP (tornillos, lija y barniz de
  Ferretería Industrial Santa Cruz), la envió y la Admin la aprobó; el almacenero la recibió desde el celular en tres veces
  (RC-2026-0001 con lote del barniz, RC-2026-0002, RC-2026-0003) y quedó *Recibida*. La web la muestra en inglés completo
  con el idioma de la empresa en inglés.
