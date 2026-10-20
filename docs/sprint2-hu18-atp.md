# Sprint 2 · HU-18 Disponible para prometer (ATP)

> **Responsable original (PDF):** no asignada.
> **Implementación (Fase 3):** livi. ATP discreto (APICS) calculado al vuelo y persistido en
> `plan_maestro_produccion.disponible_para_prometer`.

| Tarea | Descripción | Estado |
|---|---|---|
| HU-18 | Consultar el ATP de un producto terminado por período | Hecha (`GET /api/mps/atp`) |
| HU-18 | Persistir el ATP al consolidar pedidos firmes | Hecha (`POST /api/mps/consolidar`) |
| HU-18 | Mostrar el ATP en la grilla del MPS (frontend) | Pendiente (Sp2-08) |

## 0. Punto de partida

`V11` creó `plan_maestro_produccion.disponible_para_prometer` con
`CHECK (disponible_para_prometer >= 0)`, y la entidad ya la mapeaba, pero **nadie la calculaba**:
todas las filas quedaban en `0`. El ATP no existía en ninguna rama.

## 1. Archivos modificados

| Archivo | Cambio |
|---|---|
| `inventory/InventoryService.java` | Nuevo método público `disponibleTotal(Long articuloId)`: suma el stock disponible del artículo usando su repositorio. Es el **único** punto de acceso del MPS al inventario (no se acopla al repositorio de otro dominio). |
| `mrp/MpsDtos.java` | Records `AtpPeriodo` (año, semana, MPS, firmes, ATP) y `AtpResponse` (artículo, stock inicial y períodos). |
| `mrp/MpsService.java` | `calcularAtp(...)`, `construirAtp(...)` y `persistirAtp(...)`; la consolidación persiste el ATP. |
| `mrp/MpsController.java` | `GET /api/mps/atp`. |
| `src/test/.../mrp/MpsIntegrationTest.java` | 6 pruebas nuevas de ATP (22 en total). |

## 2. Endpoint

```http
GET /api/mps/atp?idArticulo={id}&anio={año}&semanaDesde={n}&semanaHasta={n}
```
Todos los filtros salvo `idArticulo` son opcionales. Permiso: `MPS_CONSULTAR`.

```json
{
  "idArticulo": 1,
  "codigoArticulo": "PT-MESA",
  "descripcionArticulo": "Mesa de madera",
  "unidadMedida": "und",
  "stockInicial": 15.0000,
  "periodos": [
    { "anio": 2026, "semanaPeriodo": 43, "mps": 100.0000, "pedidosFirmes": 40.0000, "atp": 75.0000 },
    { "anio": 2026, "semanaPeriodo": 45, "mps": 80.0000,  "pedidosFirmes": 30.0000, "atp": 50.0000 }
  ]
}
```

## 3. Fórmula (ATP discreto APICS)

El horizonte se divide en **bandas**: cada banda empieza en una semana con recepción del MPS
(`cantidad_mps_final > 0`) y termina en la semana anterior a la recepción siguiente.

```
ATP(banda k) = MPS(recepción de la banda)
             + stockInicial          (solo si k = 0)
             − Σ pedidosFirmes(semanas de la banda)
```

Detalles de implementación:

- **Stock inicial:** `InventoryService.disponibleTotal(idArticulo)` (suma de `stock.cantidad_disponible`);
  solo se suma a la primera banda.
- **Pedidos firmes:** se obtienen del **servicio público**
  `PedidoClienteService.demandaFirmeSemanal(desde, hasta)` (pedidos `CONFIRMADO`), agrupados por
  semana ISO.
- **Última banda:** se extiende hasta el **31 de diciembre del año de la última recepción**, de modo
  que los pedidos firmes posteriores a la última recepción también la consumen. Si hay pedidos
  firmes después de la última recepción, el horizonte se alarga hasta esa semana.
- **Solo se informan períodos con recepción** (`mps > 0`). Las semanas sin recepción no generan
  banda propia: su demanda se acumula en la banda vigente.
- **Sobreventa:** el ATP devuelto puede ser **negativo**; es información válida para el planificador.

## 4. Persistencia

`POST /api/mps/consolidar` recalcula el ATP de cada artículo afectado y lo guarda en
`disponible_para_prometer` de **todas** sus filas del MPS (las bandas sin recepción quedan en el
ATP de su banda, y las filas sin banda en `0`).

> ⚠️ La columna tiene `CHECK (disponible_para_prometer >= 0)`. Un ATP negativo (sobreventa) se
> **persiste como `0`**, pero el endpoint `GET /api/mps/atp` sí devuelve el valor negativo real.
> Esta diferencia está documentada en el Javadoc de `persistirAtp`.

## 5. Validaciones y errores

| Regla | Dónde | Respuesta |
|---|---|---|
| `idArticulo` es obligatorio | Servicio | 400 |
| `semanaDesde > semanaHasta` | Servicio | 400 |
| Artículo inexistente | Servicio | 404 |
| Token ausente/inválido / sin permiso | Seguridad | 401 / 403 |

## 6. Notas para quien integre o consuma este módulo

- **No hay tabla nueva ni migración:** el ATP vive en la columna que ya creó `V11`.
- **El ATP no reserva stock.** Es informativo: la reserva real (`cantidad_reservada`) llega con las
  órdenes de venta/producción (HU-26..33).
- **Dependencia de inventario:** si se corrige el stock con movimientos, el ATP al vuelo cambia de
  inmediato; el valor persistido solo se actualiza al consolidar.
- **Frontend (Sp2-08):** la grilla del MPS puede pintar `disponibleParaPrometer` y ofrecer una
  vista de bandas con `GET /api/mps/atp`.

## 7. Estado de verificación

- **`./mvnw verify` (perfil `test`, H2):** *MpsIntegrationTest* **22/22** en verde, con 6 pruebas de
  ATP: cálculo con stock inicial, consumo de pedidos firmes por banda, bandas múltiples, ausencia de
  recepciones (lista vacía), rango inválido (400) y artículo inexistente (404).
- **Perfil `postgres` (PostgreSQL 16.4):** `GET /api/mps/atp` → `200` con el período calculado;
  tras crear un pedido firme de 40 y consolidar, el MPS devolvió `pedidosFirmes = 40` y el ATP
  `60`, confirmando la coherencia consolidación ↔ ATP.
