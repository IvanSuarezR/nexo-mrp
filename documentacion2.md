# documentacion2.md — Bitácora de integración del Sprint 2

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
| Secuencia Flyway destino | V11 SaaS · V12 permisos MRP/reportes · V13 POQ · V14 notificaciones · **V15 pedidos** |
| Modelo multi-tenant canónico | El de `bruno`/`ev-H`: `Long idEmpresa` + `config/tenant` + `X-Tenant-Id` |
| Esquema de pedidos | El **autoritativo es V11** (`db2.5.txt`), no el de Sp2-01/02 → se alineó el Java a V11 |

---

## Paso 0 — Preparación

- `git fetch origin` (sin novedades).
- Identidad de git local del repo: `livi <brunohidalgo763@gmail.com>`.
- `AGENTS.md` no existe en ninguna rama remota → los untracked (`AGENTS.md`,
  `sprint2_grupo8.pdf`) se conservan al cambiar de rama.
- Restaurado `grupo_8_sprint_N1 (2).docx` (venía borrado en el árbol de `bruno`).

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
- Verificado que **no hay duplicado de V11**: el rename `V11→V14` de `ev-H` (notificaciones)
  ganó sobre el `V11__hu42_notificaciones.sql` de `main`.

## Paso 3 — Fusionar pedidos (`feature/sp2-02`)

```bash
git merge origin/feature/sp2-02-crud-pedidos --no-edit   # merge c467a30
```

- **Limpio.** Aporta solo 9 archivos: el paquete `demand` (7 clases), la migración de pedidos y
  `docs/sprint2-hu16-pedidos-cliente.md`.
- Dato: el merge-base con `sp2-02` es `main`; `sp2-02` **no** añade rutas frontend (las rutas
  *placeholder* `mps`/`proveedores`/`pedidos-clientes` ya existen en `main` y en `ev-H`).

## Paso 4 — Renumerar la migración de pedidos

```bash
git mv .../V12__sprint2_pedidos_cliente.sql .../V15__sprint2_pedidos_cliente.sql
```

- `uniq -c -w4` sin duplicados: secuencia **V1..V15** única.

## Paso 5 — Hallazgo clave: V11 ya crea el esquema de pedidos

Al revisar `V11__sprint2_5_saas.sql` (y contrastarlo con `db2.5.txt`) se confirmó que **V11 ya
crea** `pedido_cliente`, `pedido_cliente_detalle`, `proveedor`, `articulo_proveedor` y
`plan_maestro_produccion`, con el esquema del documento. Además `mrp_pegging` referencia
`pedido_cliente(id_pedido)`.

Consecuencias:

1. El `CREATE TABLE pedido_cliente` de `sp2-02` **colisionaba** con V11 (tabla ya existente) y su
   esquema era distinto (`cliente_nombre`, `cliente_contacto`, `fecha_registro`, `creado_en`,
   estados `FIRME/CANCELADO`).
2. **Decisión:** V11/`db2.5.txt` es autoritativo → se alineó el Java de `demand` a V11 y **V15 se
   redujo a la siembra de permisos**.
3. El `MrpService` **no** lee `pedido_cliente` (consume `plan_maestro_produccion`), así que el
   cambio no afecta al motor.

## Paso 6 — Alineación de `demand` a V11 + multi-tenant

Cambios en `backend/.../demand/`:

| Archivo | Cambio |
|---|---|
| `EstadoPedido.java` | 5 estados de V11: `BORRADOR`, `CONFIRMADO`, `EN_PRODUCCION`, `COMPLETADO`, `CANCELADO`. |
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

- `docs/sprint2-hu16-pedidos-cliente.md` reescrito para reflejar el diseño integrado (esquema
  V11, permisos `PEDIDOS`, multi-tenant, migración V15).

---

## Commits de la Fase 1

| Commit | Mensaje |
|---|---|
| `90862ac` | Merge `origin/main` into `integration/sprint2` |
| `c467a30` | Merge `origin/feature/sp2-02-crud-pedidos` into `integration/sprint2` |
| `fa38526` | feat(demand): integrar HU-16 pedidos alineado a V11 y multi-tenant |

## Estado de la secuencia Flyway (verificado con `uniq -c -w4`)

```
V1..V10 (Sprint 1) · V11__sprint2_5_saas · V12__add_mrp_reportes_permisos ·
V13__add_parametro_planificacion_poq · V14__hu42_notificaciones · V15__sprint2_pedidos_cliente
```

Sin versiones duplicadas.

---

## Pendiente de la Fase 1

1. **HU-25 Proveedores:** portar las entidades `compras` de `Martinez` refactorizadas al tenant de
   `bruno` **y crear controller/service/DTO** (hoy no existen). Las tablas `proveedor` y
   `articulo_proveedor` **ya las crea V11**, así que solo faltaría código Java (y quizá un `V16`
   de permisos `PROVEEDORES`).
2. **Verificación (BLOQUEADA en este entorno):** `./mvnw -B -ntp verify` y `npm test`/`npm run build`.
   El entorno actual **no tiene JDK 25, Node, Docker ni Maven**, por lo que no se puede compilar ni
   ejecutar pruebas aquí. Debe correrse en una máquina con toolchain.
3. **Publicar** la rama y abrir PR hacia `staging-main`.

_(Se irá actualizando a medida que avance la Fase 1.)_
