# Sprint 2 · HU-17 Plan Maestro de Producción (MPS)

> **Responsable original (PDF):** Yavita Cardozo Jose Daniel (Sp2-05…Sp2-09, marcadas como
> *"Completado"* en el documento, pero **no existían en ninguna rama**).
> **Implementación (Fase 3):** livi. CRUD backend + consolidación de pedidos firmes, sobre el
> esquema autoritativo `plan_maestro_produccion` de `V14__sprint2_5_saas.sql` / `docs/base-de-datos/db2.5.txt`.

| Tarea Jira | Descripción | Estado |
|---|---|---|
| Sp2-05 | Modelar el Plan Maestro de Producción por producto, período y estado | Hecha (entidad ya existía en `bruno`/`ev-H`) |
| Sp2-06 | Consolidar los pedidos firmes como demanda del MPS | Hecha (`POST /api/mps/consolidar`) |
| Sp2-07 | Endpoints para crear, editar y aprobar el Plan Maestro | Hecha (CRUD + consolidación) |
| Sp2-08 | Grilla del MPS con horizonte y períodos configurables | Pendiente (frontend) |
| Sp2-09 | Probar la consistencia del MPS y sus restricciones por horizonte | Hecha (16 pruebas de integración) |

## 0. Punto de partida

En `bruno`/`ev-H` existían **solo** `PlanMaestroProduccion` (entidad) y su repositorio; el motor MRP
los consumía, pero **no había ninguna forma de cargar el MPS** (era el mayor bloqueante para el MRP
de punta a punta). El PDF daba HU-17 por completada, pero el código no estaba en ninguna rama.

**El esquema es el de `V14`/`docs/base-de-datos/db2.5.txt`** (tabla plana `artículo × período`), sin columna de estado ni
cabecera de plan. Por eso el "aprobar" de Sp2-07 se materializa como **consolidación** (acción que
fija `cantidad_pedidos_firmes` y recalcula `cantidad_mps_final`), en vez de un estado persistido.

## 1. Archivos del módulo (`bo.edu.uagrm.nexomrp.mrp`)

| Archivo | Tarea | Descripción |
|---|---|---|
| `PlanMaestroProduccion.java` | Sp2-05 | Entidad de `plan_maestro_produccion` (ya existía). |
| `PlanMaestroProduccionRepository.java` | Sp2-07 | Se añadieron `findByIdAndEmpresaId`, `buscar` (filtros), `findByClave` y los `exists` de unicidad. |
| `MpsDtos.java` | Sp2-07 | Records `MpsRequest`, `MpsResponse`, `ConsolidarRequest`, `ConsolidacionResponse` con validaciones Jakarta. |
| `MpsService.java` | Sp2-06/07 | CRUD con tenant y validaciones + consolidación de pedidos firmes. |
| `MpsController.java` | Sp2-07 | Endpoints REST bajo `/api/mps`. |
| `db/migration/V16__sprint2_mps_permisos.sql` | Integración | Siembra permisos `MPS` (la tabla ya la crea V14). |
| `demand/DemandaFirmeSemanal.java` | Sp2-06 | Record público con la demanda firme agregada por artículo y semana ISO. |
| `demand/PedidoClienteService.java` | Sp2-06 | Método público `demandaFirmeSemanal(desde, hasta)` (el MPS no accede al repositorio de pedidos). |
| `src/test/.../mrp/MpsIntegrationTest.java` | Sp2-09 | 16 pruebas de integración (H2, perfil `test`). |

## 2. Decisiones de diseño

- **MPS plano `artículo × período`** (`semana_periodo`, `anio`), con clave única
  `uq_mps_empresa_art_periodo (id_empresa, id_articulo, semana_periodo, anio)`.
- **La demanda que consume el MRP es `cantidad_mps_final`.** Si el cliente no la envía, el servicio la
  calcula como `max(pronosticada, pedidos_firmes)` (regla APICS de fusión pronóstico/pedidos).
- **Solo productos terminados.** Se valida `tipo == PRODUCTO_TERMINADO` y artículo activo. El motor
  MRP consume el MPS para los artículos con `low_level_code == 0`, que es el caso de los PT sin padre
  en el BOM.
- **Consolidación (Sp2-06):** `POST /api/mps/consolidar` toma los pedidos `CONFIRMADO` del tenant con
  `fecha_comprometida` en el rango, los agrupa por `(artículo, semana ISO)`, crea la fila del MPS si no
  existe, fija `cantidad_pedidos_firmes` y recalcula `cantidad_mps_final = max(pronosticada, firmes)`.
- **Sin acceso cruzado a repositorios:** `mrp` usa el **servicio público** `PedidoClienteService`
  (regla del proyecto), no el repositorio de `demand`.
- **Eliminación física** (`DELETE`): la tabla no tiene baja lógica ni estado.
- **Multi-tenant:** toda consulta se filtra por `id_empresa` (JWT `empresaId` o cabecera
  `X-Tenant-Id`; por defecto el tenant `1`).

## 3. Modelo de datos (idéntico a V14 / db2.5.txt)

### `plan_maestro_produccion`
| Columna | Tipo | Notas |
|---|---|---|
| `id_mps` | BIGINT identity, PK | |
| `id_empresa` | BIGINT NOT NULL | FK → `empresa`, multi-tenant |
| `id_articulo` | BIGINT NOT NULL | FK → `articulo` (RESTRICT) |
| `semana_periodo` | INT NOT NULL | `CHECK (semana_periodo > 0)` |
| `anio` | INT NOT NULL | `CHECK (anio >= 2026)` |
| `cantidad_pronosticada` | NUMERIC(14,4) NOT NULL | `>= 0`, por defecto `0` |
| `cantidad_pedidos_firmes` | NUMERIC(14,4) NOT NULL | `>= 0`, por defecto `0` |
| `cantidad_mps_final` | NUMERIC(14,4) NOT NULL | `>= 0`; **demanda que consume el MRP** |
| `disponible_para_prometer` | NUMERIC(14,4) NOT NULL | `>= 0` (insumo de HU-18, ATP) |

`uq_mps_empresa_art_periodo UNIQUE (id_empresa, id_articulo, semana_periodo, anio)` ·
índice `idx_mps_empresa_periodo (id_empresa, anio, semana_periodo)`.

## 4. API

Todas las rutas requieren autenticación (`Authorization: Bearer <token>`).

| Método y ruta | Permiso requerido | Éxito | Descripción |
|---|---|---|---|
| `GET /api/mps` | `PERMISO_MPS_CONSULTAR` | 200 | Lista filas del MPS con filtros opcionales. |
| `GET /api/mps/{id}` | `PERMISO_MPS_CONSULTAR` | 200 | Obtiene una fila del MPS. |
| `POST /api/mps` | `PERMISO_MPS_CREAR` | 201 | Crea una fila `(artículo, período)`. |
| `PUT /api/mps/{id}` | `PERMISO_MPS_EDITAR` | 200 | Edita cantidades y/o el período. |
| `DELETE /api/mps/{id}` | `PERMISO_MPS_ELIMINAR` | 204 | Elimina la fila. |
| `POST /api/mps/consolidar` | `PERMISO_MPS_EDITAR` | 200 | Consolida pedidos firmes como demanda del MPS. |

**Quién puede qué** (sembrado en `V16`): `ADMINISTRADOR` y `JEFE_PRODUCCION` tienen todos los
permisos `MPS`; `PLANIFICADOR` solo `CONSULTAR` (es insumo del cálculo MRP).

### Filtros del listado (todos opcionales)
`idArticulo`, `anio`, `semanaDesde`, `semanaHasta`. Orden: año, semana y código de artículo. Sin
paginación.

### Ejemplo de petición (POST y PUT)
```json
{
  "idArticulo": 1,
  "anio": 2026,
  "semanaPeriodo": 44,
  "cantidadPronosticada": 100,
  "cantidadPedidosFirmes": 40
}
```
Si se omite `cantidadMpsFinal`, se calcula `max(100, 40) = 100`.

### Ejemplo de respuesta
```json
{
  "id": 9,
  "idArticulo": 1,
  "codigoArticulo": "PT-MESA",
  "descripcionArticulo": "Mesa Industrial 1.80m",
  "unidadMedida": "PZA",
  "anio": 2026,
  "semanaPeriodo": 44,
  "cantidadPronosticada": 100.0000,
  "cantidadPedidosFirmes": 40.0000,
  "cantidadMpsFinal": 100.0000,
  "disponibleParaPrometer": 0.0000
}
```

### Consolidación
```json
// POST /api/mps/consolidar  (cuerpo opcional: sin él usa el horizonte configurado)
{ "desde": "2026-10-26", "hasta": "2026-11-01" }
```
```json
{
  "filas": 1,
  "mps": [
    { "id": 9, "idArticulo": 1, "codigoArticulo": "PT-MESA", "anio": 2026, "semanaPeriodo": 44,
      "cantidadPronosticada": 100.0000, "cantidadPedidosFirmes": 30.0000,
      "cantidadMpsFinal": 100.0000, "disponibleParaPrometer": 0.0000 }
  ]
}
```

## 5. Validaciones y errores

Formato estándar del proyecto (`ApiError`).

| Regla | Dónde | Respuesta |
|---|---|---|
| Artículo, año y semana obligatorios | Bean Validation | 400 |
| Año `>= 2026`; semana entre 1 y 53 | Bean Validation | 400 |
| Cantidades `>= 0` y máx. 4 decimales | Bean Validation | 400 |
| `semanaDesde > semanaHasta` en el listado | Servicio | 400 |
| `desde > hasta` en la consolidación | Servicio | 400 |
| El artículo existe | Servicio | 404 |
| El artículo está **activo** y es **`PRODUCTO_TERMINADO`** | Servicio | 400 |
| Fila duplicada `(empresa, artículo, semana, año)` | Servicio | 409 |
| Fila inexistente (o de otra empresa) | Servicio | 404 |
| Token ausente/inválido / sin permiso | Seguridad | 401 / 403 |

## 6. Notas para quien integre o consuma este módulo

- **Para el frontend (Sp2-08):** la ruta `/mps` existe como *placeholder* (roles PLANIFICADOR y
  JEFE_PRODUCCION). La grilla debe usar `GET /api/mps?idArticulo=&anio=` y ofrecer
  `POST`/`PUT`/`DELETE` según `MPS_CREAR`/`MPS_EDITAR`/`MPS_ELIMINAR`, más un botón "Consolidar
  pedidos firmes".
- **HU-18 (ATP):** `GET /api/mps/atp` calcula el ATP por bandas y la consolidación lo persiste en
  `disponible_para_prometer`; ver `docs/sprint-2/produccion/hu18-atp.md`.
- **Numeración de migraciones:** `V16` (V14 ya usa el esquema SaaS; V15 es de pedidos). Flyway falla
  si dos ramas crean la misma versión.
- **Perfiles:** `local` usa H2 con `ddl-auto: update` y Flyway off; `postgres` usa Flyway y
  `ddl-auto: validate`, por lo que migración y entidades deben coincidir en nombres y tipos.

## 7. Estado de verificación

- **`./mvnw verify` (perfil `test`, H2):** *MpsIntegrationTest* **16/16** en verde al cerrar HU-17;
  la suite quedó en **22/22** al agregar las pruebas de ATP (HU-18).
- Cobertura: creación (cálculo de `cantidad_mps_final`), duplicados (409), validaciones (400),
  artículo inexistente (404), listado con filtros, rango inválido (400), aislamiento por tenant
  (`X-Tenant-Id`), permisos (403 para solo-consulta), edición con detección de clave duplicada,
  eliminación y consolidación (crear fila, prevalencia del pronóstico, ignorar no confirmados).
- **Perfil `postgres` (PostgreSQL 16.4):** `Successfully validated 16 migrations`, aplicada
  `V16` (*now at version v16*), `ddl-auto=validate` **OK** y arranque OK. Comprobación funcional:
  login de admin + `GET /api/mps` → `200 []`, filtros → `200`, rango inválido → `400`.
