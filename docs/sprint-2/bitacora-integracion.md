# Bitácora de integración del Sprint 2

Registro cronológico de la **Fase 1 (Unificación)** del plan descrito en `AGENTS.md`.
Rama de trabajo: `integration/sprint2` (base `origin/ev-H` + `origin/main` + pedidos).

- Fecha de inicio: 19-oct-2026
- Autor: livi `<brunohidalgo763@gmail.com>`
- Objetivo Fase 1: unificar `ev-H` + `main` + pedidos (`feature/sp2-02`) en una sola línea,
  una sola secuencia Flyway, y dejar `verify` + `npm test` + `npm run build` en verde.

---

## Resumen de decisiones de la Fase 1

| Tema | Decisión |
|---|---|
| Base de integración | `origin/ev-H` (`53bf6e3`), la rama más integrada |
| Ramas fusionadas | `origin/main` y `origin/feature/sp2-02-crud-pedidos` |
| `Martinez` | **No** se fusiona en bloque (multi-tenant incompatible + HU-25 sin API) |
| Secuencia Flyway destino | V11 notificaciones · V12 permisos MRP/reportes · V13 POQ · V14 SaaS · **V15 pedidos** |
| Modelo multi-tenant canónico | El de `bruno`/`ev-H`: `Long idEmpresa` + `config/tenant` + `X-Tenant-Id` |
| Esquema de pedidos | El **autoritativo es V14** (`docs/base-de-datos/db2.5.txt`), no el de Sp2-01/02 → se alineó el Java al esquema SaaS |

---

## Paso 0 — Preparación

- `git fetch origin` (sin novedades).
- Identidad de git local del repo: `livi <brunohidalgo763@gmail.com>`.
- `AGENTS.md` no existe en ninguna rama remota → los untracked (`AGENTS.md`,
  `sprint2_grupo8.pdf`) se conservan al cambiar de rama.
- Restaurado `docs/entregables/grupo_8_sprint_N1.docx` (venía borrado en el árbol de `bruno`).

## Paso 1 — Crear la rama de integración

```bash
git checkout -b integration/sprint2 origin/ev-H
```

- Creada en `53bf6e3` siguiendo `origin/ev-H`.

## Paso 2 — Fusionar `main`

```bash
git merge origin/main --no-edit      # merge 90862ac
```

- **Limpio, sin conflictos.** 6 archivos: workflows, `NotificacionService`, 2 pruebas y
  `notificaciones.html`.
- Se preserva `V11__hu42_notificaciones.sql` porque ya se aplicó en la base de producción con el
  despliegue de `main` del 14-oct. La migración SaaS se renumera de V11 a V14; así Flyway mantiene
  el historial existente y ejecuta las nuevas migraciones desde V12 en adelante.

## Paso 3 — Fusionar pedidos (`feature/sp2-02`)

```bash
git merge origin/feature/sp2-02-crud-pedidos --no-edit   # merge c467a30
```

- **Limpio.** Aporta solo 9 archivos: el paquete `demand` (7 clases), la migración de pedidos y
  `docs/sprint-2/demanda/hu16-pedidos-cliente.md`.
- Dato: el merge-base con `sp2-02` es `main`; `sp2-02` **no** añade rutas frontend (las rutas
  *placeholder* `mps`/`proveedores`/`pedidos-clientes` ya existen en `main` y en `ev-H`).

## Paso 4 — Renumerar la migración de pedidos

```bash
git mv .../V12__sprint2_pedidos_cliente.sql .../V15__sprint2_pedidos_cliente.sql
```

- `uniq -c -w4` sin duplicados: secuencia **V1..V15** única.

## Paso 5 — Hallazgo clave: V14 ya crea el esquema de pedidos

Al revisar `V14__sprint2_5_saas.sql` (y contrastarlo con `docs/base-de-datos/db2.5.txt`) se confirmó que **V14 ya
crea** `pedido_cliente`, `pedido_cliente_detalle`, `proveedor`, `articulo_proveedor` y
`plan_maestro_produccion`, con el esquema del documento. Además `mrp_pegging` referencia
`pedido_cliente(id_pedido)`.

Consecuencias:

1. El `CREATE TABLE pedido_cliente` de `sp2-02` **colisionaba** con V14 (tabla ya existente) y su
   esquema era distinto (`cliente_nombre`, `cliente_contacto`, `fecha_registro`, `creado_en`,
   estados `FIRME/CANCELADO`).
2. **Decisión:** V14/`docs/base-de-datos/db2.5.txt` es autoritativo → se alineó el Java de `demand` al esquema SaaS y **V15 se
   redujo a la siembra de permisos**.
3. El `MrpService` **no** lee `pedido_cliente` (consume `plan_maestro_produccion`), así que el
   cambio no afecta al motor.

## Paso 6 — Alineación de `demand` al esquema SaaS + multi-tenant

Cambios en `backend/.../demand/`:

| Archivo | Cambio |
|---|---|
| `EstadoPedido.java` | 5 estados de V14: `BORRADOR`, `CONFIRMADO`, `EN_PRODUCCION`, `COMPLETADO`, `CANCELADO`. |
| `PedidoCliente.java` | Mapea `codigo_pedido`, `cliente`, `fecha_emision`, `fecha_comprometida`, `estado`; añade `id_empresa` (patrón de `ev-H`) + `@PrePersist` con `TenantContext`. |
| `PedidoClienteDetalle.java` | PK `id_pedido_detalle` (antes `id_detalle`). |
| `PedidoClienteRepository.java` | `findConDetalleById(id, idEmpresa)` y `buscar(idEmpresa, …)` filtran por tenant; añade `existsByIdEmpresaAndCodigoPedidoIgnoreCase`. |
| `PedidoClienteDtos.java` | `PedidoRequest(codigoPedido?, cliente, fechaComprometida, lineas)`; respuesta con `codigoPedido`, `cliente`, `fechaEmision`, `fechaComprometida`, `estado`. |
| `PedidoClienteService.java` | Resuelve tenant, genera `codigo_pedido` si falta, valida duplicado por empresa, valida fecha contra `fecha_emision`. |
| `PedidoClienteController.java` | Permisos propios `PERMISO_PEDIDOS_CONSULTAR/CREAR/EDITAR/CANCELAR`. |

## Paso 7 — Migración V15 + permisos

`V15__sprint2_pedidos_cliente.sql` ahora solo:

- `INSERT INTO permiso (modulo, accion)` → `PEDIDOS` × `CONSULTAR/CREAR/EDITAR/CANCELAR`
  (`ON CONFLICT (modulo, accion) DO NOTHING`; existe `uq_modulo_accion`).
- Asigna esos permisos a `PLANIFICADOR`, `ADMINISTRADOR` y `JEFE_PRODUCCION`.

## Paso 8 — Documentación

- `docs/sprint-2/demanda/hu16-pedidos-cliente.md` reescrito para reflejar el diseño integrado (esquema
  V14, permisos `PEDIDOS`, multi-tenant, migración V15).

---

## Paso 9 — Entorno de verificación (instalación local, sin root)

El entorno no tenía toolchain (ni `java`, `node`, `npm`, `docker` ni `mvn`) y `sudo` pide
contraseña, por lo que `pacman` no era usable (además solo ofrece JDK 27). Se instaló localmente
**solo lo que el proyecto pide**:

| Herramienta | Versión | Ruta |
|---|---|---|
| JDK (Temurin) | 25.0.4.1 | `~/.local/toolchains/jdk25` |
| Node | 24.21.0 | `~/.local/toolchains/node24` |
| npm | 11.19.0 | incluido en Node |

- Descargados de `api.adoptium.net` y `nodejs.org` (red OK).
- `frontend/src/environments/license.ts` copiado desde `license.example.ts`.
- Los tests del frontend usan **jsdom** (no requieren navegador).
- Docker **no** se instaló: el perfil de pruebas (`test`) usa H2 en memoria y Flyway off, así que
  `./mvnw verify` y `npm test` no lo necesitan. El perfil `postgres` queda para verificación manual.

Comandos de verificación lanzados:

```bash
export JAVA_HOME="$HOME/.local/toolchains/jdk25"
export PATH="$JAVA_HOME/bin:$HOME/.local/toolchains/node24/bin:$PATH"
cd backend  && ./mvnw -B -ntp verify
cd frontend && npm ci && npm test -- --watch=false && npm run build
```

---

## Paso 10 — Resultados de verificación y bug encontrado

### Frontend ✅

- `npm ci` OK · **122 pruebas en 15 suites aprobadas** · `ng build` **OK**
  (solo un *warning* de presupuesto de bundle: 842 kB vs 500 kB).

### Backend ❌ → ✅ (bug preexistente de `ev-H`)

`./mvnw -B -ntp verify` dio **48 pruebas, 5 fallos**:

```
MrpIntegrationTest.testFlujoCompletoCalculoMrpDeterminista      (NN de PT Mesa = 25)
MrpPoliticaLoteIntegrationTest.testCasoA_CantidadFija...        (ROP = 50)
MrpPoliticaLoteIntegrationTest.testCasoB_CantidadFija...        (ROP = 75)
MrpPoliticaLoteIntegrationTest.testCasoC_PoliticaPOQ...         (POQ = 45)
ReportIntegrationTest.testConsultaFaltantesCriticos             (faltantes >= 1)
```

Se reejecutaron las mismas pruebas sobre un `git worktree` limpio de **`origin/ev-H`** y dieron
**exactamente los mismos 5 fallos** → **no los causó la integración**.

**Causa raíz (bug date-dependiente en `MrpService`):** para cargar el MPS del horizonte se usaba

```java
int minSemana = periodos.get(0).semana();
int maxSemana = periodos.get(periodos.size() - 1).semana();
mpsRepository.findByEmpresaIdAndAnioAndSemanaBetween(empresaId, anioBase, minSemana, maxSemana);
```

Con un horizonte de 12 semanas que **cruza el fin de año** (hoy: semanas 43/2026 … 02/2027),
`maxSemana (2) < minSemana (43)` y el `BETWEEN 43 AND 2` **no devuelve nada** → sin demanda el MRP
no genera necesidades netas, órdenes ni faltantes, y fallan las 5 pruebas.

**Fix aplicado:** agrupar los períodos del horizonte **por año** y consultar el rango real de
semanas de cada año:

```java
Map<Integer, List<PeriodoSemanal>> periodosPorAnio = new LinkedHashMap<>();
for (PeriodoSemanal periodo : periodos) {
    periodosPorAnio.computeIfAbsent(periodo.anio(), k -> new ArrayList<>()).add(periodo);
}
List<PlanMaestroProduccion> mpsList = new ArrayList<>();
for (Map.Entry<Integer, List<PeriodoSemanal>> e : periodosPorAnio.entrySet()) {
    int minSemana = e.getValue().stream().mapToInt(PeriodoSemanal::semana).min().orElse(0);
    int maxSemana = e.getValue().stream().mapToInt(PeriodoSemanal::semana).max().orElse(0);
    mpsList.addAll(mpsRepository.findByEmpresaIdAndAnioAndSemanaBetween(
            empresaId, e.getKey(), minSemana, maxSemana));
}
```

Tras el fix, las 3 clases vuelven a pasar (**12/12**) y la **verificación completa del backend** da
**48 pruebas, 0 fallos → BUILD SUCCESS**.

### Resumen de verificación (Fase 1)

| Verificación | Resultado |
|---|---|
| `./mvnw -B -ntp verify` (perfil `test`, H2) | ✅ **48/48**, BUILD SUCCESS |
| `npm ci` | ✅ |
| `npm test` (Vitest/jsdom) | ✅ **122/122** en 15 suites |
| `npm run build` | ✅ (solo *warning* de presupuesto de bundle) |
| Perfil `postgres` (Flyway on + `validate`) | ✅ **15/15 migraciones**, `validate` OK, arranque OK |

---

## Paso 11 — Verificación del perfil `postgres` (Flyway on + `ddl-auto=validate`)

Objetivo: detectar colisiones de esquema/entidades que el perfil `test` (Flyway off) oculta.

Sin Docker ni PostgreSQL en el entorno, se usaron los binarios de PostgreSQL 16.4 que empaqueta
Zonky para pruebas (`.txz` dentro de un `.jar` de Maven Central):

```bash
curl -sSL -o epg.jar "https://repo1.maven.org/maven2/io/zonky/test/postgres/embedded-postgres-binaries-linux-amd64/16.4.0/embedded-postgres-binaries-linux-amd64-16.4.0.jar"
python3 -c "import zipfile; zipfile.ZipFile('epg.jar').extract('postgres-linux-x86_64.txz','.')"
tar -xJf postgres-linux-x86_64.txz -C ~/.local/toolchains/pgsql
```

Se inicializó un clúster efímero (`initdb -U nexomrp --auth=trust`) en `/tmp/opencode/pgdata`,
escuchando en `127.0.0.1:55432`, y se arrancó el backend con perfil `postgres`:

```bash
JWT_SECRET=... DB_URL=jdbc:postgresql://127.0.0.1:55432/postgres DB_USERNAME=nexomrp \
  java -jar target/nexomrp-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres
```

**Resultados:**

- `DbValidate`: *Successfully validated 15 migrations*.
- `DbMigrate`: aplicó **V1…V15** (`Successfully applied 15 migrations ... now at version v15`).
- **Hibernate `ddl-auto=validate` pasó** → las entidades coinciden con el esquema de Flyway
  (incluida la tabla `pedido_cliente` de V14 y los permisos `PEDIDOS` de V15).
- Segundo arranque (idempotencia): *Schema "public" is up to date. No migration necessary.*
- Prueba funcional: `/actuator/health` → `{"status":"UP"}` · `/api/system/info` → `{"status":"UP",...}`.
- Único aviso benigno: `relation "idx_articulo_low_level" already exists, skipping`.

> Nota: el clúster era efímero y se detuvo al terminar (`pg_ctl stop`). No se versionó nada.

---

## Commits de la Fase 1

| Commit | Mensaje |
|---|---|
| `90862ac` | Merge `origin/main` into `integration/sprint2` |
| `c467a30` | Merge `origin/feature/sp2-02-crud-pedidos` into `integration/sprint2` |
| `fa38526` | feat(demand): integrar HU-16 pedidos alineado a V11 y multi-tenant |
| `37759e5` | docs: AGENTS.md + bitácora de la Fase 1 |
| `2801c8f` | docs(agents): HU-25 se mueve a Fase 3 |
| `bceab7a` | docs(bitacora): HU-25 a Fase 3 y verificación pendiente |
| `0623149` | fix(mrp): cargar MPS por año para horizontes que cruzan fin de año |
| `1d8a673` | docs(bitacora): cierre de verificación Fase 1 |
| `c6234fd` | docs(bitacora): rama integration/sprint2 publicada en origin (sin PR) |

## Estado de la secuencia Flyway (verificado con `uniq -c -w4`)

```
V1..V10 (Sprint 1) · V11__hu42_notificaciones · V12__add_mrp_reportes_permisos ·
V13__add_parametro_planificacion_poq · V14__sprint2_5_saas ·
V15__sprint2_pedidos_cliente · V16__sprint2_mps_permisos
```

Sin versiones duplicadas.

---

## Pendiente de la Fase 1

1. ✅ **Rama publicada:** `integration/sprint2` (tracking `origin/integration/sprint2`).
   _No se abrió PR todavía_ (decisión del usuario: solo push).
2. ✅ **Perfil `postgres` verificado** (Flyway on + `ddl-auto=validate`): 15/15 migraciones y
   `validate` OK sobre PostgreSQL 16.4 efímero. Ver *Paso 11*.

> **HU-25 Proveedores** se movió a la **Fase 3** (coherente con el criterio de la Fase 1): requiere
> crear controller/service/DTO nuevos y rehacer su multi-tenant. Las tablas `proveedor` y
> `articulo_proveedor` ya existen por V14.

## Herramientas locales instaladas (sin root)

Como el entorno no tenía toolchain y `sudo` pide contraseña, se instaló localmente en
`~/.local/toolchains/`:

```bash
export JAVA_HOME="$HOME/.local/toolchains/jdk25"
export PATH="$JAVA_HOME/bin:$HOME/.local/toolchains/node24/bin:$PATH"
```

JDK Temurin 25.0.4.1 y Node 24.21.0 (npm 11.19.0). No se instaló Docker (no lo piden los perfiles
de prueba).

---

## Fase 2 — Optimización (auditoría)

Se auditó la rama integrada contra los ítems de la Fase 2 del plan. **La mayoría ya se cumple**,
porque `ev-H` (la base) ya venía ordenada:

| Ítem del plan | Estado | Evidencia |
|---|---|---|
| Frontend por dominios (no estructura antigua de `bruno`) | ✅ | `features/`: administracion, auth, catalogo, dashboard, inventario, mrp, notificaciones, perfil, reportes (no hay `articulos`/`bom`/`movimientos`) |
| Path aliases + fronteras ESLint | ✅ | `eslint.config.js` + aliases `@core/*`, `@shared/*`, `@env/*` |
| `npm run lint` en verde | ✅ | **exit 0** (0 errores, 115 *warnings* preexistentes, casi todos de accesibilidad en plantillas) |
| Un solo `TenantContext` | ✅ | único en `config/tenant/TenantContext.java` (no existe `security/TenantContext`) |
| Un solo `MrpService`/`MrpController` | ✅ | un único par en `mrp/` |
| Sin duplicados de paquetes/clases | ✅ | `find … -printf %f | sort | uniq -d` → vacío |
| Sin restos del multi-tenant de `Martinez` | ✅ | no hay entidad `Empresa` ni `@ManyToOne Empresa` |

**Ítems pendientes de decisión** (no ejecutados unilateralmente):

1. **Consolidar `docs/base-de-datos/historico/sprint2_actualizada.sql` → `docs/base-de-datos/db2.5.txt`.** El `.sql` (364 líneas) es una
   versión previa incompleta (sin tablas MRP); `docs/base-de-datos/db2.5.txt` (480 líneas) es la referencia completa.
   Opciones: eliminar el `.sql` o marcarlo como obsoleto en su cabecera.
2. **Rama `pizarro`**: obsoleta (Sprint 1, ya contenida en `main`). Borrarla es una operación de
   remoto destructiva → requiere confirmación.
3. **Actualizar `staging-main`**: se hace vía PR/merge tras publicar (pendiente; el usuario pidió
   no abrir PR por ahora).

### UI pendiente (rutas *placeholder* → Fase 3)

`mps`, `proveedores`, `solicitudes-compra`, `ordenes-compra`, `pedidos-clientes`, `atp`,
`ordenes-produccion`, `registrar-consumo` (8 rutas cargan `PlaceholderFeature`). `reportes` ya está
cableado a `InformesComponent`.

---

## Fase 3 — HU-17 Plan Maestro de Producción (backend)

Se eligió **HU-17 (MPS)** como primer trabajo de la Fase 3 porque **bloqueaba el MRP de punta a
punta**: había entidad y repositorio, pero ninguna forma de cargar el plan.

### Hallazgo

- El PDF (`sprint2_grupo8.pdf`, tareas Sp2-05…Sp2-09) da HU-17 por **"Completado"**, pero se
  verificó que **no existe CRUD de MPS en ninguna rama** (solo la entidad en `bruno`/`ev-H`).
- El esquema autoritativo es el de `V14`/`docs/base-de-datos/db2.5.txt`: tabla **plana** `plan_maestro_produccion`
  (`artículo × período`), **sin columna de estado ni cabecera de plan**. Por eso el "aprobar" de
  Sp2-07 se materializó como **consolidación**, no como estado persistido.

### Implementado (paquete `bo.edu.uagrm.nexomrp.mrp`)

| Archivo | Qué aporta |
|---|---|
| `MpsController.java` | Endpoints `/api/mps` (GET lista/uno, POST, PUT, DELETE) + `POST /api/mps/consolidar`, con permisos `PERMISO_MPS_*`. |
| `MpsService.java` | CRUD con multi-tenant, validaciones y la consolidación de pedidos firmes. |
| `MpsDtos.java` | Records `MpsRequest`/`MpsResponse`/`ConsolidarRequest`/`ConsolidacionResponse` con validaciones Jakarta. |
| `PlanMaestroProduccionRepository.java` | `findByIdAndEmpresaId`, `buscar` (filtros), `findByClave` y `exists` de unicidad. |
| `demand/DemandaFirmeSemanal.java` | Record público: demanda firme agregada por artículo y semana ISO. |
| `demand/PedidoClienteService.java` | Método público `demandaFirmeSemanal(desde, hasta)` (el MPS **no** accede al repositorio de pedidos). |
| `V16__sprint2_mps_permisos.sql` | Siembra permisos `MPS` para ADMINISTRADOR/JEFE_PRODUCCION (todo) y PLANIFICADOR (consultar). |
| `src/test/.../mrp/MpsIntegrationTest.java` | **16 pruebas** de integración. |

### Reglas de negocio

- **Demanda del MRP = `cantidad_mps_final`.** Si no se envía, se calcula
  `max(pronosticada, pedidos_firmes)` (regla APICS de fusión pronóstico/pedidos).
- **Solo productos terminados** activos (`tipo == PRODUCTO_TERMINADO`); el MRP consume el MPS de los
  artículos con `low_level_code == 0`.
- **Consolidación (Sp2-06):** agrupa los pedidos `CONFIRMADO` del tenant por `(artículo, semana ISO)`
  según `fecha_comprometida`, crea la fila del MPS si no existe, fija `cantidad_pedidos_firmes` y
  recalcula `cantidad_mps_final`.
- **Multi-tenant** por `id_empresa` (JWT `empresaId` o cabecera `X-Tenant-Id`).

### Verificación

- `./mvnw -B -ntp test -Dtest=MpsIntegrationTest` → **16/16 en verde**.
- `./mvnw -B -ntp verify` completo → **64/64** (48 previas + 16 nuevas), BUILD SUCCESS.
- Perfil `postgres` (PostgreSQL 16.4): `V16` aplicada y `ddl-auto=validate` OK; `GET /api/mps` → `200`.
- Documentación: `docs/sprint-2/produccion/hu17-mps.md`.

_(Se irá actualizando a medida que avance el trabajo.)_

---

## Fase 3 — HU-25, HU-18 y HU-23 (backend del Sprint 2 completo)

Continuación de la Fase 3 tras HU-17. Orden acordado: **HU-25 → HU-18 → HU-23**.

### HU-25 · Gestión de proveedores

- Se reimplementó el paquete `compras` sobre el multi-tenant canónico (`Long idEmpresa`), sin
  mergear `Martinez`: `Proveedor`, `ArticuloProveedor`, repositorios, DTOs, service y controller.
- **`razon_social` es el identificador único por empresa** (`uq_proveedor_empresa_razon`): no se
  añadió `codigo_proveedor` ni se tocó `V14`.
- Baja **lógica** (`DELETE` → `activo = false`) y reactivación; un único proveedor predeterminado
  por artículo.
- Migración propia: `V17__sprint2_proveedores_permisos.sql` (solo permisos; las tablas ya existen).
- Pruebas: `ProveedorIntegrationTest` (22).

### HU-18 · Disponible para prometer (ATP)

- `InventoryService.disponibleTotal(articuloId)` como punto público de acceso al stock (el MPS no
  usa el repositorio de inventario).
- ATP discreto APICS por bandas en `MpsService`: stock inicial solo en la primera banda, pedidos
  firmes acumulados por banda y última banda hasta fin del año de la última recepción.
- `GET /api/mps/atp` y persistencia en `disponible_para_prometer` al consolidar (clamp a `0` por el
  `CHECK >= 0`; el endpoint informa el valor negativo real).
- Pruebas: 6 nuevas en `MpsIntegrationTest` (22 en total).

### HU-23 · Pegging visible

- `PedidoClienteService.demandaFirmeDetallada` + record `DemandaFirmePedido`.
- `MrpService.generarPegging`: **pasada posterior** sobre las órdenes ya persistidas (no dentro del
  bucle del motor); nivel 0 con pedidos firmes y remanente de pronóstico; componentes heredan el
  artículo padre y el pedido de origen.
- `GET /api/mrp/corridas/{id}/pegging` (`PERMISO_MRP_CONSULTAR`); `@OnDelete(CASCADE)` en
  `MrpPegging.ordenPlanificada` para que H2 y PostgreSQL coincidan.
- Pruebas: cadena pedido → PT → componente en `MrpIntegrationTest` (3/3).

### Hallazgo y corrección: multi-tenant latente

Al probar el flujo completo en PostgreSQL apareció que **`V14` agregó `id_empresa NOT NULL` a diez
tablas del Sprint 1, pero solo `Articulo` la mapeaba**. El perfil `postgres` arrancaba
(`ddl-auto=validate` no detecta columnas que sobran) pero fallaba al insertar un BOM
(`null value in column "id_empresa"`), lo que impedía ejecutar el MRP de punta a punta.

Se creó `config/tenant/TenantEntity` (`@MappedSuperclass` con `id_empresa` y asignación desde
`TenantContext` en `@PrePersist`) y se aplicó a `Bom`, `BomDetalle`, `Almacen`, `Ubicacion`,
`Stock`, `MovimientoInventario`, `CalendarioFabrica`, `ParametroSistema` y
`ParametroPlanificacion`. También se alinearon las restricciones únicas de `almacen`, `stock` y
`calendario` con `V14`.

### Verificación

- `./mvnw -B -ntp verify` → **93/93** en verde (BUILD SUCCESS).
- Frontend: `npm test` → **122/122**; `npm run build` → OK.
- Perfil `postgres` (PostgreSQL 16.4): `V17` aplicada (*now at version v17*),
  `ddl-auto=validate` OK. Flujo E2E verificado con curl: artículos + BOM + MPS + ATP →
  pedido firme → consolidación (ATP `100 → 60`) → MRP → órdenes + matriz + **pegging**
  (PT 40 contra pedido 1; MP 80 contra pedido 1 y 120 de pronóstico) → CRUD de proveedores con
  baja lógica y reactivación.
- Documentación: `docs/sprint-2/compras/hu25-proveedores.md`, `docs/sprint-2/produccion/hu18-atp.md`,
  `docs/sprint-2/mrp/hu23-pegging.md`.

---

## Fase 4 — Frontend del Sprint 2 (UI de las HU)

Plan por etapas en `docs/arquitectura/frontend-guia.md` §22 (estructura y patrones en `docs/arquitectura/frontend-guia.md` §1–§21).

| Etapa | Alcance | Verificación | Commit |
|---|---|---|---|
| 0 | Permisos `PEDIDOS_*`/`MPS_*`/`PROVEEDORES_*` + zonas eslint | lint 0 errores / 115 warnings | — |
| 1 | HU-25 `features/compras/proveedores` | `npm test` 135/135 · build OK | `8e0e522` |
| 2 | HU-16 `features/produccion/pedidos-clientes` | `npm test` 148/148 | `0faa8ab` |
| 3 | HU-17 `features/produccion/mps` | `npm test` 158/158 | `1653df8` |
| 4 | HU-18 ATP como pestaña de MPS | `npm test` 165/165 | `f0a2aa4` |
| 5 | HU-23 `features/mrp/pegging` | `npm test` 173/173 | `606f96b` |
| 6 | QA + `mrp/*` a `permissionGuard` | `npm test` 173/173 · lint 115 warnings | `f58791f` |
| 7 | Limpieza de navegación (placeholders y stubs) | `npm test` 173/173 · build OK · lint 0 errores/115 warnings | `30b72e0` |

- Dos dominios nuevos (`compras`, `produccion`) con ruta canónica + alias de los placeholders viejos
  (`/proveedores`, `/pedidos-clientes`, `/mps`, `/atp`), eliminados de `app.routes.ts`; los ítems
  del sidebar migran de `roleGuard`/`isPlaceholder` a `permissionGuard` con su permiso.
- Selección de artículos con `getArticulos()` propio de cada feature (sin cruzar la frontera de
  `catalogo`).

### Verificación E2E con `postgres` (Flyway on)

Base limpia `nexomrp_e2e` en el PostgreSQL local: **Flyway aplicó V1..V17 de cero sin colisiones**
(prueba de que la secuencia unificada es válida), `ddl-auto=validate` OK.

E2E por HTTP (script en `/tmp/opencode/e2e.py`, mismas llamadas que hace la UI): login, siembra de
PT + MP + BOM + parámetros, y luego **64/64 verificaciones** sobre HU-25 (incluida baja lógica y
reactivación), HU-16 (código del pedido, `CANCELADO` por `DELETE`, validaciones 400), HU-17
(consolidación de firmes = 180), HU-18 (ATP con `stockInicial`), HU-19/37/21/22 (corrida, matriz
24 filas, 3 órdenes con desfase, 1 excepción), HU-23 (pegging PT→MP con `pedidoOrigenId`), HU-38/40
(XLSX 4.2 KB y PDF con cabecera `%PDF`) y HU-42 (listado con y sin filtros, resumen, marcado de
leída y "leer todas").

### Hallazgo y corrección: `GET /api/notificaciones` devolvía 500 en PostgreSQL

`NotificacionRepository.filtrar` filtraba por fechas con el patrón `(:desde IS NULL OR
n.creadaEn >= :desde)`. Con PostgreSQL/pgjdbc, Hibernate emite **parámetros posicionales distintos**
para cada aparición de `:desde`, y el que solo aparece dentro de un `IS NULL` queda **sin tipo
inferible** → `ERROR: could not determine data type of parameter $6` (HTTP 500). H2 lo tolera, por
eso las 93 pruebas del perfil `test` no lo detectaban; es exactamente el tipo de fallo que solo
aparece con `postgres`/Flyway on.

Corrección (`COALESCE`, que aporta el contexto de tipo y mantiene la semántica):

```sql
AND n.creadaEn >= COALESCE(:desde, n.creadaEn)
AND n.creadaEn <= COALESCE(:hasta, n.creadaEn)
```

Tras el cambio: `./mvnw -B -ntp verify` → **93/93** en verde, y el listado de notificaciones
responde 200 con y sin filtros.

### Etapa 7 — Limpieza de navegación

Objetivo: quitar del menú las ventanas que no llevaban a ninguna parte y dejar HU-21/22 donde ya
funcionan.

- **Retiradas las 4 ventanas *placeholder* de HU-26..33** (`/solicitudes-compra`, `/ordenes-compra`,
  `/ordenes-produccion`, `/registrar-consumo`): no tenían backend ni van a tenerlo en el Sprint 2.
  Se eliminaron sus rutas, sus ítems de sidebar, el componente `PlaceholderFeature` y la bandera
  `isPlaceholder` (quedaban muertos). Las URLs viejas ahora caen en `**` → dashboard.
- **Retirados los 2 stubs de HU-21/22** (`/mrp/ordenes-planificadas`, `/mrp/excepciones`): la UI
  real vive en las pestañas del diálogo de detalle de corrida. Las URLs **redirigen** a
  `/mrp/ejecucion` para no romper enlaces guardados.
- **Grupo «Operación Planta» eliminado** (solo contenía «Registrar Consumo»); el sidebar queda en
  **8 grupos / 18 ítems**.
- **Coherencia de guardas:** los ítems de MRP del sidebar pasan de `roles: ['PLANIFICADOR']` a
  `permission: MRP_CONSULTAR`, igual que sus rutas (`permissionGuard`).
- Specs actualizados: `routes.spec.ts` (redirects y URLs retiradas) y `sidebar-menu.spec.ts`
  (conteos y visibilidad por rol/permiso).

### Pendiente de la Fase 4

- Prueba manual **en navegador** contra el backend integrado (el E2E anterior es por HTTP).
- Sprint 2.5 (fuera de alcance).

