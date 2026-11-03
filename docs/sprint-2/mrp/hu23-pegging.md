# Sprint 2 · HU-23 Pegging visible

> **Responsable original (PDF):** no asignada.
> **Implementación (Fase 3):** livi. Pegging **agregado** calculado como pasada posterior sobre las
> órdenes planificadas ya persistidas por el MRP.

| Tarea | Descripción | Estado |
|---|---|---|
| HU-23 | Trazar cada orden planificada hasta su pedido de origen | Hecha (nivel 0: pedidos firmes) |
| HU-23 | Trazar componentes hasta el artículo padre | Hecha (hereda el pedido del padre) |
| HU-23 | Consultar el pegging de una corrida | Hecha (`GET /api/mrp/corridas/{id}/pegging`) |
| HU-23 | Visualización gráfica del pegging (frontend) | Pendiente |

## 0. Punto de partida

`V14` creó la tabla `mrp_pegging` (`id_pegging`, `id_orden_planificada`, `id_articulo_padre`,
`id_pedido_origen`, `cantidad_asignada`) y `bruno`/`ev-H` ya tenían la entidad `MrpPegging`, pero
**el motor nunca insertaba filas**: la tabla siempre estaba vacía y no había endpoint de consulta.

## 1. Archivos modificados

| Archivo | Cambio |
|---|---|
| `demand/DemandaFirmePedido.java` | Nuevo record público: pedido, artículo, año, semana y cantidad. |
| `demand/PedidoClienteService.java` | Nuevo método público `demandaFirmeDetallada(desde, hasta)`: pedidos `CONFIRMADO` con su `id`, ordenados por fecha comprometida. |
| `mrp/MrpPeggingRepository.java` | Nuevo repositorio: filas por corrida (opcionalmente filtradas por artículo), con *fetch* de la orden y su artículo. |
| `mrp/MrpDtos.java` | `PeggingFilaResponse` con artículo, artículo padre, pedido de origen, cantidad y semana. |
| `mrp/MrpService.java` | `generarPegging(...)` como **pasada posterior** y `obtenerPegging(...)`. |
| `mrp/MrpPegging.java` | `@OnDelete(CASCADE)` en la orden: el DDL de H2 coincide con el `ON DELETE CASCADE` de `V14` y los borrados de corrida no dejan huérfanos. |
| `mrp/MrpController.java` | `GET /api/mrp/corridas/{id}/pegging`. |
| `src/test/.../mrp/MrpIntegrationTest.java` | Prueba de la cadena pedido → PT → componente. |

## 2. Endpoint

```http
GET /api/mrp/corridas/{id}/pegging?articuloId={opcional}
```
Permiso: `MRP_CONSULTAR`. `404` si la corrida no existe o es de otra empresa.

```json
[
  {
    "id": 2,
    "ordenPlanificadaId": 3,
    "corridaId": 2,
    "articuloId": 1,
    "articuloCodigo": "PT-MESA",
    "articuloDescripcion": "Mesa de madera",
    "articuloPadreId": null,
    "articuloPadreCodigo": null,
    "pedidoOrigenId": 1,
    "pedidoOrigen": "PED-2026-0001 · Hotel Mirador del Urubó",
    "cantidadAsignada": 40.0000,
    "semanaPeriodo": 43
  },
  {
    "id": 3,
    "ordenPlanificadaId": 4,
    "corridaId": 2,
    "articuloId": 2,
    "articuloCodigo": "MP-TABLA",
    "articuloDescripcion": "Tabla de pino",
    "articuloPadreId": 1,
    "articuloPadreCodigo": "PT-MESA",
    "pedidoOrigenId": 1,
    "pedidoOrigen": "PED-2026-0001 · Hotel Mirador del Urubó",
    "cantidadAsignada": 80.0000,
    "semanaPeriodo": 43
  }
]
```

## 3. Cómo se calcula

La pasada se ejecuta **después** de persistir las órdenes (no dentro del bucle del motor), con las
órdenes ya materializadas y el horizonte del MRP.

1. **Nivel 0 (productos terminados):** para cada artículo con `low_level_code = 0` y cada período
   con MPS > 0 se construyen los orígenes:
   - cada pedido firme del artículo en esa semana aporta `(idPedido, cantidad)`;
   - si la suma de pedidos firmes **no cubre** el MPS, el remanente se agrega como origen
     **pronóstico** (`idPedido = null`).
   - si los pedidos **superan** el MPS, se recortan proporcionalmente hasta la cantidad del MPS.
2. **Asignación a órdenes:** las órdenes del artículo se recorren en orden y consumen los orígenes de
   su semana (FIFO por pedido), generando una fila de pegging por cada par orden–origen con la
   cantidad asignada.
3. **Niveles inferiores:** los orígenes de un componente se construyen a partir de las órdenes del
   padre (según la relación del BOM), heredando el `pedidoOrigenId` y registrando `articuloPadre`.
   Así se conserva la cadena **pedido → producto terminado → componentes**.
4. Los artículos se procesan ordenados por `low_level_code` ascendente: los padres siempre se
   resuelven antes que los hijos.
5. **Artículos fantasma:** no tienen órdenes y, como cada fila de `mrp_pegging` cuelga de una orden,
   tampoco filas propias. Sus orígenes pasan en la misma semana a sus componentes (`pasarOrigenesDeFantasma`),
   multiplicados por la cantidad y la merma del BOM, conservando el pedido y el **padre real**: el
   componente queda colgado del producto que usa el fantasma, también si hay un fantasma dentro de otro. Si
   el componente apuntara al fantasma, la cadena se cortaría en un artículo sin filas. Solo cuando el
   fantasma está en el nivel superior (plan maestro directo sobre él) el padre es el propio fantasma.

### Aproximación documentada

El pegging es **agregado**, no exhaustivo:

- No desagrega el consumo por número de orden padre: si un componente alimenta dos órdenes del mismo
  producto terminado en la misma semana, las filas se generan contra la cadena del padre sin
  distinguir cuál orden consumió cada unidad.
- Los requerimientos que no provienen de un pedido firme quedan con `pedidoOrigenId = null`
  (pronóstico).
- El stock disponible no participa del pegging: solo las órdenes planificadas (las necesidades netas).

Estas limitaciones están documentadas en el Javadoc de `generarPegging` y son suficientes para la
HU-23 ("pegging visible"); la desagregación exacta queda para una mejora posterior.

## 4. Validaciones y errores

| Regla | Dónde | Respuesta |
|---|---|---|
| Corrida inexistente o de otra empresa | Servicio | 404 |
| `articuloId` inexistente en la corrida | Servicio | lista vacía |
| Token ausente/inválido / sin permiso | Seguridad | 401 / 403 |

## 5. Notas para quien integre o consuma este módulo

- **No hay migración nueva:** la tabla la crea `V14` y la entidad ya existía; solo se añadió el
  `ON DELETE CASCADE` en el mapeo para que H2 y PostgreSQL se comporten igual.
- **Borrar una corrida** elimina sus órdenes y, en cascada, sus filas de pegging.
- **Persistencia:** el pegging se guarda al ejecutar el MRP (`POST /api/mrp/ejecutar`), no al
  consultarlo. Una corrida antigua conserva el pegging calculado con los pedidos de ese momento.
- **Frontend:** para pintar el árbol pedido → PT → componentes basta agrupar por `pedidoOrigenId` y
  usar `articuloPadreId` como relación padre-hijo.

## 6. Estado de verificación

- **`./mvnw verify` (perfil `test`, H2):** *MrpIntegrationTest* **3/3** en verde. La prueba crea un
  pedido firme de 10 PT, ejecuta el MRP y verifica que el componente (`MP-TABLA`, 100 unidades)
  queda con `articuloPadre = PT-MESA` y `pedidoOrigenId = 1`.
- **Artículos fantasma (`MrpIntegrationTest`, 03/11/2026):** con un producto, un fantasma y sus
  componentes, cada componente queda con el producto como padre y con el pedido firme, sin filas para el
  fantasma; también con un fantasma dentro de otro y con el plan maestro sobre el propio fantasma.
- **Datos de demostración (PostgreSQL 18, 03/11/2026):** en la corrida oficial de Muebles Chiquitanos
  ninguna fila corresponde a `SE-KIT-001` ni a `SE-KIT-002`, ni como artículo ni como padre. Sus componentes
  cuelgan de los productos que usan el juego (`CP-CER-001`, de `PT-ROP-001` y `PT-ROP-002`), y el selector de
  artículo de la pantalla no ofrece los juegos.
- **Perfil `postgres` (PostgreSQL 16.4):** corrida `PG-E2E-2` con un pedido firme de 40 y MPS de 100.
  El pegging devolvió tres filas coherentes: PT 40 contra el pedido 1, MP 80 contra el pedido 1
  (2 unidades por PT) y MP 120 como pronóstico (`pedidoOrigenId = null`).
