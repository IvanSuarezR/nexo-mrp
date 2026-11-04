# AGENTS.md

NexoMRP: monolito modular (Spring Boot 4 + Angular 22) para planificación de requerimientos
de materiales (MRP). **El idioma de trabajo del proyecto es español**: documentación, commits,
comentarios y respuestas deben ir en español.

> **Estado al 30/10/2026.** `staging-main` integra el Sprint 2 (13 HU, backend y UI) y el
> **Sprint Especial** completo (HU-48…54: SaaS, tres niveles de usuario, bitácora de auditoría,
> reportes/BI con QBE traducido por IA, personalización, respaldos y app móvil en `mobile/` con guía
> de ayuda), más el manual de usuario. `main` (producción) tiene todo eso desde el 30/10 (PR #9–#11),
> con datos de demostración (Actions › Datos de demostración); cada paso a producción es un PR
> `staging-main` → `main` y requiere aprobación. Estado por HU
> en `docs/sprint-especial/README.md`; qué cambió del 28 al 30/10, lecciones y pendientes en
> `docs/sprint-especial/cambios-2026-10-28-al-30.md`. Las mejoras del 30/10 (consola del Super Admin
> con ficha de empresa, ajuste de suscripción, miembros y bitácoras con clave; mejora de plan en dos
> pasos; Configuración y modo oscuro por persona, `V42`; asistente del manual con IA en web y celular;
> app sin "Servidor") y las del 03/11 (valor del inventario, ABC por impacto, fantasmas, tablas a 1280 px, letra de 12 px,
> Tablero BI) están en `docs/sprint-especial/cambios-2026-10-30-mejoras.md`. Las trece empresas
> de demostración de producción y el recorrido de la web con cada rol (Actions › Recorrido de la web) están
> en `docs/sprint-especial/datos-de-demostracion.md`. Las secciones
> "Estado de ramas" y "Plan de implementación" de abajo son el registro histórico de la unificación
> del Sprint 2.
>
> Documentación: índice en `docs/README.md` (por tema y por sprint/módulo).

## Para retomar el trabajo (personas y asistentes de IA)

1. Lee `docs/sprint-especial/cambios-2026-10-28-al-30.md` y `cambios-2026-10-30-mejoras.md` (qué se
   hizo y qué falta) y el capítulo del manual (`docs/manual-usuario/`) de la pantalla que vas a tocar.
2. Menú y rutas por **permiso** (`permission` / `permissionGuard`), no por rol fijo: las empresas
   crean roles propios. `roleGuard` solo para administración o plataforma.
3. Si cambias un botón, un texto o un flujo, actualiza el manual y el tema del asistente:
   `backend/src/main/resources/ayuda/web.json` (web) y, si la tarea existe en el celular,
   `mobile/assets/guia.json`, copiándolo sobre `backend/src/main/resources/ayuda/movil.json` (una
   prueba falla si difieren). Guía en `docs/sprint-especial/ayuda/asistente-del-manual.md`.
4. En la interfaz no van etiquetas de proceso ("HU-xx", "Sprint") ni códigos internos: nombres
   legibles.
5. PrimeNG 22: `class`, no `styleClass`, en `p-select` (ver `docs/arquitectura/frontend-guia.md`).
6. Credenciales solo por nombre de variable (`.env.verify.local` es local y está ignorado por git).
   Anula en las pruebas las variables locales que puedan filtrarse (`application-test.yml`).
7. Documenta cada cambio en el `.md` de su módulo (`docs/<sprint>/<módulo>/`) y verifica viendo la
   pantalla en modo claro y oscuro, no solo con pruebas.

## UI/UX skills

Estética, accesibilidad, prohibiciones, voz e íconos del proyecto están en `.ux-profile.md` (lo leen
los skills de vectorlab-ux-skills y `frontend-design`). Edítalo directamente si cambian.
Antes de tocar UI o textos, lee `.ux-profile.md` y el skill del tema (`page-patterns`, `viewports`,
`forms`, `surfaces`, `loaders`, `empty-states`, `motion`). Antes de crear una página, nombra su
patrón con `page-patterns` (el esqueleto de listado está en la guía del frontend, sección 13).
Las pantallas deben pasar `viewports` a 375px y 1280px, y el contraste en claro y oscuro.
Antes de terminar UI, corre `ux-audit`.

Skills de ingeniería por tarea: `code-review` antes de abrir un PR, `testing-strategy` al diseñar
pruebas de una HU, `debug` ante un error sin causa clara, `deploy-checklist` antes del PR
`staging-main` → `main` (migraciones Flyway y secretos) y `tech-debt` para priorizar limpieza.

---

## Comandos (Linux/macOS)

Los scripts `scripts/*.ps1` son **solo Windows** (`.\mvnw.cmd`, `npm.cmd`). En otros SO usa los
comandos directos:

Backend (requiere **JDK 25**):

```bash
cd backend
./mvnw -B -ntp verify                  # pruebas + validación (perfil test, H2 en memoria)
./mvnw -B -ntp test -Dtest=MrpIntegrationTest   # una sola clase de pruebas
./mvnw spring-boot:run                 # perfil local por defecto (H2 en archivo, Flyway off)
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Frontend (Node 24.21, npm 11):

```bash
cd frontend
cp src/environments/license.example.ts src/environments/license.ts   # OBLIGATORIO, ver abajo
npm ci
npm test                 # Vitest vía @angular/build:unit-test (NO Karma)
npm test -- --run src/app/routes.spec.ts   # un solo spec
npm start                # ng serve + proxy a localhost:8080
npm run build
npm run lint             # ESLint con las reglas de fronteras (eslint.config.js)
```

App móvil (Flutter 3.47, Android):

```bash
cd mobile
flutter pub get
flutter analyze && flutter test
flutter build apk --release --split-per-abi   # APK por arquitectura (el de x86_64 para MEmu); apunta a la nube
flutter build apk --release --split-per-abi --dart-define=API_URL=http://127.0.0.1:8080   # APK contra el backend local
adb reverse tcp:8080 tcp:8080                 # el emulador o el teléfono usan el backend local
```

- La app **no pide servidor**: depuración → `127.0.0.1:8080`; release → la nube, salvo `API_URL`.

- **`frontend/src/environments/license.ts` está en `.gitignore` y lo importa `app.config.ts`**:
  sin él fallan `build` y `test`. CI lo crea copiando `license.example.ts`. No lo subas.
- PostgreSQL completo: `docker compose up --build`. Solo la base: `docker compose up -d postgres`
  (perfil `postgres`, requiere `.env` copiado de `.env.example`).

## Perfiles y pruebas

- `local` (default): H2 persistente en `backend/data/` (ignorado por git), Flyway **off**,
  `ddl-auto=update`, consola en `/h2-console`.
- `test`: H2 en memoria, Flyway off, `create-drop`. Anota las pruebas nuevas con
  `@ActiveProfiles("test")`.
- `postgres`: Flyway **on** y `ddl-auto=validate` (el esquema lo manda Flyway).
- Verificación previa a merge (lo que corre CI): `./mvnw -B -ntp verify` en backend,
  `npm test && npm run build` en frontend y `flutter analyze && flutter test` en `mobile/`.
- Las pruebas sobre PostgreSQL (`*PostgresIntegrationTest`) solo corren con
  `NEXOMRP_TEST_POSTGRES_URL`, `…_USERNAME` y `…_PASSWORD` definidas.

## Arquitectura backend

- Paquete raíz `bo.edu.uagrm.nexomrp`. Cada dominio es autocontenido
  (controller / service / modelo / repo / DTO): `auth`, `catalog`, `bom`, `inventory`,
  `settings`, `security`, `system`, `common`, `config`; Sprint 2: `mrp`, `reports`,
  `notification`, `demand`, `compras`; Sprint Especial: `saas`, `config/tenant`, `auditoria`,
  `respaldos` y `common/almacenamiento` (archivos locales o Google Cloud Storage); `costos` (costo
  unitario con precio de proveedor y BOM, para la clase ABC y el valor del inventario).
- Un dominio puede usar servicios públicos de otro, pero **no** acceder directamente a sus
  repositorios ni tablas.
- Migraciones Flyway en `backend/src/main/resources/db/migration/V{n}__nombre.sql`. No edites
  migraciones ya aplicadas: **agrega una versión nueva**. Solo se aplican con perfil `postgres`.

## Seguridad y multi-tenant

- JWT HS256 (`SecurityConfig`). **`JWT_SECRET` debe tener ≥ 32 caracteres o el backend no
  arranca.** Roles → `ROLE_*`, permisos → `PERMISO_*`.
- Rutas públicas: `/api/auth/login`, `/api/system/info`, `/actuator/health/**`.
  `/api/users/**` solo ADMINISTRADOR.
- **Multi-tenant**: `TenantContext` (ThreadLocal) lo fija `TenantInterceptor` solo desde el claim
  JWT `empresaId`; la cabecera `X-Tenant-Id` se ignora (el intento del Super Admin queda en el log).
  Un usuario sin empresa recibe 403. Las entidades extienden `TenantEntity` (`@TenantId`); sin tenant,
  Hibernate usa un centinela que no devuelve filas. Para tareas en segundo plano: `TenantContext.runAs`.
- **Niveles**: Super Admin (plataforma: `/api/saas/**`, `/api/users`, `/api/roles`,
  `/api/auditoria`; `PlataformaAccesoInterceptor` le niega los datos de las empresas), Admin y Usuario.
- Interceptores de plan: `SuscripcionInterceptor` (402 sin suscripción activa) y
  `PlanModuleInterceptor` (403 si el plan no incluye el módulo).
- Convenciones de código: `.editorconfig` (Java 4 espacios, resto 2). Prettier del frontend:
  `printWidth 100`, `singleQuote`. Commits `feat(mrp): ...`, `fix(users): ...`, `docs: ...`.
- Frontend: colores con los tokens del tema (`text-ink`, `bg-card`, `border-line`, `bg-brand`…), nunca
  fijos (`text-[#0F172A]`): así siguen el color de la empresa y el modo oscuro
  (`docs/arquitectura/frontend-guia.md`, sección 12). Las etiquetas del menú se traducen como
  `MENU.<etiqueta>` en `public/i18n/es.json` y `en.json`.

## Flujo git

- `main`: producción; cada push dispara `deploy-gcp.yml` (Google Cloud Run + Cloud SQL).
- `staging-main`: integración del sprint; push y PR disparan `ci.yml`.
- Ramas de trabajo: `feature/sp-XX-descripcion`, `fix/descripcion`.
- No versionar `.env`, `license.ts` ni `backend/data/`.

> `ci.yml` corre en cada push a `staging-main`, en los PR hacia `staging-main` o `main` y a mano;
> publica el APK de la app móvil como artefacto `nexomrp-movil-apk`.

---

# Estado de ramas y unificación (análisis)

Ramas remotas (8): `main`, `staging-main`, `bruno`, `Martinez`, `ev-H`,
`feature/sp2-01-modelo-pedido-cliente`, `feature/sp2-02-crud-pedidos`, `pizarro`.

| Rama | Tip | Fecha | Contenido del Sprint 2 |
|---|---|---|---|
| `main` = `staging-main` | `efedf95` | 14-oct | **solo HU-42** (notificaciones) |
| `bruno` | `131157f` | 14-oct | MRP (HU-19/20/21/22/37), reportes (HU-38/40), base SaaS 2.5 |
| `Martinez` | `40b8343` | 14-oct | HU-25 **solo entidades JPA** (`compras`, sin API), `empresa`, un multi-tenant **incompatible** con `bruno`, MRP parcial, notificaciones |
| `ev-H` | `53bf6e3` | **16-oct** | **la más integrada**: main + bruno (MRP/reportes/SaaS) + notif V14 + frontend MRP/reportes |
| `feature/sp2-01` | `cb0802d` | 15-oct | HU-16 pedidos: modelo `PedidoCliente` (backend, **sin multi-tenant**) |
| `feature/sp2-02` | `16c34de` | 15-oct | lo anterior + CRUD de pedidos + rutas *placeholder* (MPS, compras, producción, reportes) |
| `pizarro` | `f875556` | 18-sep | obsoleta (Sprint 1, ya contenida en `main`) |

Datos clave:
- `staging-main` es **idéntica a `main`**: nadie integró el Sprint 2 en la rama de integración.
- Todo el equipo hizo su parte, pero en ramas suelas. `main` no tiene motor MRP, reportes,
  MPS, pedidos ni proveedores.
- `ev-H` es el mejor punto de partida para unificar.

## Cobertura de HU del Sprint 2 (11 HU / 69 PHU)

| HU | Requerimiento | PHU | Estado real | Falta |
|---|---|---:|---|---|
| HU-16 | Registro de pedidos de clientes | 5 | ✅ backend (`demand`, con `id_empresa`, `V15` permisos) + UI `/produccion/pedidos-clientes` | — |
| HU-17 | Plan Maestro de Producción (MPS) | 8 | ✅ backend (`/api/mps` + consolidación de pedidos firmes; `V16` permisos) + UI `/produccion/mps` | — |
| HU-18 | Disponible para prometer (ATP) | — | ✅ backend (`GET /api/mps/atp`, persistido al consolidar) + pestaña ATP del MPS | — |
| HU-19 | Cálculo MRP | 13 | ✅ `bruno`/`ev-H` (`MrpController`, 6 endpoints) | — |
| HU-20 | Políticas de dimensionamiento de lote | 5 | ✅ `bruno`/`ev-H` | — |
| HU-21 | Órdenes planificadas con desfase | 5 | ✅ `bruno`/`ev-H` | — |
| HU-22 | Mensajes de excepción | 5 | ✅ `bruno`/`ev-H` | — |
| HU-23 | Pegging visible | — | ✅ backend (`/api/mrp/corridas/{id}/pegging`, agregado) + UI `/mrp/pegging` | — |
| HU-25 | Gestión de proveedores | 5 | ✅ backend (`/api/proveedores` + artículos; `V17` permisos) + UI `/compras/proveedores` | — |
| HU-37 | Matriz MRP por artículo | 5 | ✅ `bruno`/`ev-H` (`/api/mrp/corridas/{id}/matriz`) | — |
| HU-38 | Inventario proyectado y faltantes | 5 | ✅ `bruno`/`ev-H` (backend + UI) | — |
| HU-40 | Exportación Excel/PDF | 5 | ✅ `bruno`/`ev-H` (backend + UI) | — |
| HU-42 | Notificaciones y alertas | 8 | ✅ `main`/`ev-H`/`Martinez`/`sp2-*` (`NotificacionController`) | — |
| 2.5 | Base SaaS / multi-tenant | — | ⚠️ tablas V14 + `Long idEmpresa` + `config/tenant` (sin RBAC 2 niveles, backup ni personalización) | Sprint 2.5 |

Resumen: en `staging-main` el **Sprint 2 está completo, backend y UI**
(16, 17, 18, 19, 20, 21, 22, 23, 25, 37, 38, 40, 42). Lo pendiente es el **Sprint 2.5**.
La verificación del 28/10 corrigió cuatro defectos (conteo de artículos por corrida, orden de la
matriz al cruzar el año, acción recomendada de faltantes y alertas de excepción MRP); detalle en
`docs/sprint-2/verificacion-2026-10-28.md`.

## Sprint 1 (verificado: COMPLETO en `main`)

12 HU / 58 PHU: HU-01…08 y HU-10…13. La **HU-09 (versionado de BOM) se excluyó por decisión
de alcance** (documentado: se opera con una versión activa única). Verificado contra el código:

| HU | Requerimiento | Evidencia en `main` |
|---|---|---|
| HU-01 | Inicio de sesión | `AuthController` `/api/auth/login`, `/me`, `/logout` |
| HU-02 | Gestión de usuarios | `UsuarioController` `/api/users` |
| HU-03 | Roles y permisos | `RolController` `/api/roles`, `/roles/permisos` |
| HU-04 | Parámetros y calendario | `SettingsController` `/api/configuracion`, `/configuracion/calendario`, `/unidades-medida` |
| HU-05 | Registro de artículos | `CatalogController` `/api/articulos` |
| HU-06 | Clasificación ABC | `/api/articulos/calcular-abc`, `/{id}/clase-abc` |
| HU-07 | Registro de BOM | `BomController` `/api/boms` |
| HU-08 | Explosión e implosión | `/api/articulos/{id}/explosion`, `/implosion` |
| HU-10 | Almacenes y ubicaciones | `InventoryController` `/api/almacenes` + ubicaciones |
| HU-11 | Movimientos de inventario | `POST/GET /api/movimientos` |
| HU-12 | Saldos y Kardex | `GET /api/saldos` + `getKardex` + `kardex-dialog.ts` |
| HU-13 | Parámetros de planificación | `/api/articulos/{id}/parametros-planificacion` GET/PUT |

## Conflicto de migraciones Flyway (bloqueante)

Cada rama numeró migraciones por su cuenta; hay **versiones duplicadas**:

| Versión | Rama(s) | Archivo |
|---|---|---|
| V11 | main, Martinez, sp2-* | `V11__hu42_notificaciones.sql` |
| V11 | bruno, ev-H | `V11__sprint2_5_saas.sql` |
| V12 | bruno, ev-H | `V12__add_mrp_reportes_permisos.sql` |
| V12 | feature/sp2-01/02 | `V12__sprint2_pedidos_cliente.sql` |
| V13 | bruno, ev-H | `V13__add_parametro_planificacion_poq.sql` |
| V14 | ev-H | `V14__hu42_notificaciones.sql` |
| V14 | Martinez | `V14__sprint2_proveedores_permisos.sql` |

En `ev-H` se movieron las notificaciones a **V14** para evitar la colisión, pero `main` ya había
desplegado `V11__hu42_notificaciones.sql` en producción. Para integrar de forma compatible se
conserva esa migración exactamente como V11 y se renumera el nuevo esquema SaaS a **V14**; V12,
V13 y V15–V17 permanecen en su secuencia.

## Conflicto de modelo multi-tenant (bloqueante al mergear `Martinez`)

`bruno`/`ev-H` y `Martinez` implementan el multi-tenant de forma **estructuralmente
incompatible**; mergearlos tal cual produce conflictos masivos:

| Aspecto | `bruno` / `ev-H` | `Martinez` |
|---|---|---|
| Columna `id_empresa` en entidades | `private Long idEmpresa` | `@ManyToOne private Empresa empresa` |
| Clase `TenantContext` | `config/tenant/TenantContext` (ThreadLocal) | `security/TenantContext` (`@Component`) |
| Resolución | `TenantInterceptor` + cabecera `X-Tenant-Id` + claim `empresaId` | `SecurityContextHolder` + claim `idEmpresa` |
| Paquete empresa | no existe | `empresa` (`Empresa`, `EmpresaRepository`, inicializador) |

Ambos modifican las mismas entidades del Sprint 1 (`Articulo`, `Bom`, `Almacen`, `Stock`,
`ParametroPlanificacion`…) y sus migraciones crean/replican `empresa` e `id_empresa`. **Decisión
recomendada: adoptar el modelo de `bruno`/`ev-H` (`Long` + `config/tenant` + `X-Tenant-Id`) como
canónico**, y solo portar de `Martinez` lo que aporte valor real (paquete `empresa` refactorizado
a `Long`, entidades `compras`). Ver Fase 1.

## Documentación del proyecto (fuentes de verdad)

Índice completo en `docs/README.md`. Los documentos nuevos van en `docs/<sprint>/<módulo>/`.

- `sprint2_grupo8.pdf` (117 pág.): documento integral. Sprint 2 en §10.3; backlog HU-01..47 en §10.1.7.
- `docs/sprint-especial/requisitos-docente.txt`: los 7 requisitos del Sprint Especial/2.5 (SaaS, RBAC, auditoría, reportes,
  personalización, backup, app móvil).
- `docs/base-de-datos/db2.5.txt`: **DDL de referencia del esquema 2.5** (SaaS + RBAC + bitácora + tablas MRP).
  `docs/base-de-datos/historico/sprint2_actualizada.sql` es una versión previa incompleta (sin tablas MRP).
- `docs/sprint-2/mrp/hu19-hu20-calculo-mrp-y-lotes.md`, `docs/sprint-2/reportes/hu38-hu40-reportes-y-exportacion.md`, `docs/sprint-2/guia-integracion-mrp-reportes.md`: especificación técnica de HU-19/20/38/40
  (endpoints, fórmulas APICS). `docs/sprint-2/guia-integracion-mrp-reportes.md` es la guía de integración backend↔frontend.
- `docs/manual-usuario/`: **manual de usuario** (por nivel y por módulo, web y app móvil). Escrito con
  los textos reales de las pantallas: si cambias un botón o un flujo, actualiza el capítulo.
- `docs/arquitectura/frontend-guia.md`: **guía de arquitectura y patrones del frontend** (stack, carpetas, fronteras,
  routing, señales/stores, diseño y tokens, tablas, diálogos/formularios, pruebas y checklist).
  Obligatoria para cualquier vista nueva en `frontend/`.

---

# Plan de implementación — Sprint 2 funcionando

Objetivo: unificar el trabajo de todas las ramas en una sola línea coherente, optimizar el
proyecto y luego completar las HU faltantes.

## Fase 1 — Unificación (prioridad máxima)

Base: **`ev-H`** (ya integra main + bruno MRP/reportes/SaaS + notificaciones + frontend).
**No** se mergea `Martinez` en bloque (modelo multi-tenant incompatible + HU-25 sin API).

Secuencia Flyway destino (una sola):

| Destino | Origen |
|---|---|
| `V11__hu42_notificaciones.sql` | main (ya aplicada en producción; se conserva sin cambios) |
| `V12__add_mrp_reportes_permisos.sql` | ev-H (ya está) |
| `V13__add_parametro_planificacion_poq.sql` | ev-H (ya está) |
| `V14__sprint2_5_saas.sql` | ev-H, renumerada para no reemplazar V11 aplicada |
| `V15__sprint2_pedidos_cliente.sql` | renombrar el V12 de `feature/sp2-*` |
| `V16__sprint2_mps_permisos.sql` | **nueva** (Fase 3, HU-17): permisos `MPS` |
| `V17__sprint2_proveedores_permisos.sql` | **nueva** (Fase 3, HU-25): permisos `PROVEEDORES` (las tablas ya las crea V14) |

1. **Crear la rama de integración y traer `main`:**
   ```bash
   git fetch origin
   git checkout -b integration/sprint2 origin/ev-H
   git merge origin/main                 # commits finales de main (HU-42 V11)
   ```
2. **HU-16 Pedidos** — mergear `feature/sp2-02` (aporta 9 archivos: paquete `demand`, migración y doc):
   ```bash
   git merge origin/feature/sp2-02-crud-pedidos
   # renombrar V12__sprint2_pedidos_cliente.sql -> V15__sprint2_pedidos_cliente.sql
   ```
   > **Hallazgo:** `V14__sprint2_5_saas.sql` **ya crea** `pedido_cliente` y `pedido_cliente_detalle`
   > (esquema de `docs/base-de-datos/db2.5.txt`), y `mrp_pegging` referencia `pedido_cliente(id_pedido)`. Por tanto el
   > `CREATE TABLE` de `sp2-02` colisiona y su esquema es distinto. **El esquema de V14 es autoritativo**:
   - V15 se reduce a **sembrar permisos** del módulo `PEDIDOS` (las tablas ya existen).
   - **Alinear el Java de `demand` al esquema de V14**: `codigo_pedido`, `cliente`, `fecha_emision`,
     `fecha_comprometida`, `estado` (BORRADOR/CONFIRMADO/EN_PRODUCCION/COMPLETADO/CANCELADO) y
     detalle con `id_pedido_detalle`.
   - Añadir **multi-tenant** con el modelo de `bruno` (`Long idEmpresa` + `TenantContext`), no con
     `@ManyToOne Empresa` de `Martinez`.
   - Cambiar los `@PreAuthorize` a `PERMISO_PEDIDOS_*` (hoy usan `PERMISO_ARTICULOS_*`).
3. **HU-25 Proveedores** — **hecho en la Fase 3** sobre el modelo de `ev-H`. Las tablas
   `proveedor` y `articulo_proveedor` **ya las crea V14**, así que la migración propia es solo
   `V17` (permisos `PROVEEDORES`). `razon_social` es el identificador único por empresa (no hay
   `codigo_proveedor`); la baja es lógica (`activo = false`).
4. **Verificar que no queden versiones Flyway duplicadas:**
   ```bash
   ls backend/src/main/resources/db/migration | sort -V | uniq -c -w4
   ```
5. **Verificación completa** (los paquetes `mrp`/`reports`/`demand`/`compras` deben convivir;
   revisar `SecurityConfig`, `TenantInterceptor` y `api.routes`/sidebar del frontend):
   ```bash
   cd backend && ./mvnw -B -ntp verify
   cd ../frontend && cp src/environments/license.example.ts src/environments/license.ts && npm ci && npm test && npm run build
   ```
6. **Publicar y abrir PR hacia `staging-main`** (no a `main` directamente).

Criterio de terminado (Fase 1): `ev-H` + `main` + pedidos integrados, una sola secuencia Flyway,
`verify` + `npm test` + `npm run build` en verde → **9 HU funcionales** (19, 20, 21, 22, 37, 38,
40, 42 y 16-backend). HU-17 y HU-25 se completaron en la Fase 3.

## Fase 2 — Optimización

- **Frontend**: unificar la organización. `main`/`ev-H` usan estructura por dominios
  (`features/administracion`, `catalogo`, `inventario`, ...), path aliases (`@core/*`,
  `@shared/*`, `@env/*`) y reglas de fronteras en `eslint.config.js`. `bruno` usa la estructura
  antigua (`features/articulos`, `bom`, `movimientos`, ...). Migrar lo de `bruno` a la
  estructura nueva y dejar `npm run lint` en verde.
- **Backend**: unificar nombres de paquetes; evitar duplicados de `mrp`/`reports` entre `bruno`
  y el `mrp` parcial de `Martinez` (un solo `MrpService`/`MrpController`). Reconciliar el
  multi-tenant en **una única** clase `TenantContext` (`config/tenant`).
- Consolidar `docs/base-de-datos/historico/sprint2_actualizada.sql` → `docs/base-de-datos/db2.5.txt` como única referencia.
- Revisar `pizarro`: eliminar la rama (ya está en `main`).
- Actualizar `staging-main` (hoy desactualizada) tras integrar.

## Fase 3 — HU del Sprint 2 (completo)

Backend y UI terminados (UI en los commits `8e0e522`…`606f96b`); lo pendiente es el **Sprint 2.5**:

- **HU-16 backend**: ✅ `demand` alineado al esquema SaaS de `V14`, multi-tenant y permisos `PEDIDOS` en `V15`.
  UI en `/produccion/pedidos-clientes`.
- **HU-17 MPS**: ✅ CRUD `/api/mps` (`MpsController`/`MpsService`/`MpsDtos`), consolidación de
  pedidos firmes (`POST /api/mps/consolidar`) y permisos `MPS` en `V16`. UI en `/produccion/mps`.
- **HU-18 ATP**: ✅ `GET /api/mps/atp` (ATP discreto APICS por bandas, stock vía
  `InventoryService.disponibleTotal`); se persiste en `disponible_para_prometer` al consolidar.
  Ver `docs/sprint-2/produccion/hu18-atp.md`.
- **HU-23 Pegging**: ✅ `GET /api/mrp/corridas/{id}/pegging`; pasada posterior sobre las órdenes
  persistidas, con cadena pedido → PT → componentes (aproximación agregada documentada).
  Ver `docs/sprint-2/mrp/hu23-pegging.md`.
- **HU-25 Proveedores**: ✅ API completa `/api/proveedores` (+ artículos suministrados), baja
  lógica y permisos `PROVEEDORES` en `V17`. UI en `/compras/proveedores`.
  Ver `docs/sprint-2/compras/hu25-proveedores.md`.
- **HU-24** Simulación de escenarios — no implementada.
- **HU-26..33** Órdenes de compra reales, recepción, producción — no implementadas.
- **HU-34..36** IA (pronóstico, recomendación, anomalías) — no implementadas.
- **HU-41** Bitácora de auditoría — cubierta por la bitácora inmutable de la HU-50 (`V37`).
- **Sprint Especial**: HU-48…54 integradas en `staging-main` (`V35`–`V43`; `V41` amplía los planes,
  `V42` agrega la apariencia propia de cada usuario y el permiso `PERSONALIZACION_EDITAR` y `V43` admite el
  ajuste de la suscripción en la auditoría de pagos).
  El asistente de reportes por voz (`/api/reportes/asistente-ia/consultar`, pestaña visible solo con
  el plan Avanzado) interpreta la pregunta por palabras clave, sin un modelo de IA. Las consultas QBE
  sí se traducen con un modelo compatible con OpenAI si hay clave (`ASISTENTE_IA_ENDPOINT`,
  `ASISTENTE_IA_API_KEY`, `ASISTENTE_IA_MODELO`; en local, Groq en `.env.verify.local`):
  `QbeTraductorIa` solo produce la consulta estructurada, la valida campo por campo y, sin clave o si
  falla, responde el intérprete local. Manual de usuario
  en `docs/manual-usuario/`; la guía **Ayuda** de la app (`mobile/assets/guia.json` +
  `mobile/lib/guia.dart`) responde con esos pasos según rol y plan: si cambia una pantalla, actualiza
  el capítulo del manual y el tema de la guía. Fuera de alcance: RBAC por componente de interfaz
  (tablas `formulario_vista`/`componente_ui` sin API) y la RLS de PostgreSQL (**comentada** en `V14` y
  `docs/base-de-datos/db2.5.txt`, PASO 9). Guion de presentación en
  `docs/sprint-especial/guion-presentacion.md`.
  La librería de Python para análisis de datos está en `scripts/analitica/` (pandas sobre las exportaciones de
  reportes, con la empresa de la cuenta que inicia sesión); capítulo en `docs/sprint-especial/reportes/libreria-python-analitica.md`.

## Correcciones aplicadas en la integración (Fase 1)

- **Bug MRP (preexistente en `ev-H`)**: `MrpService` cargaba el MPS con
  `anio = anioBase AND semana BETWEEN minSemana AND maxSemana`; cuando el horizonte de 12 semanas
  **cruza el fin de año** (p. ej. semanas 43/2026 → 02/2027) el `BETWEEN` se invierte y no trae
  MPS, dejando el MRP sin demanda (fallan `MrpIntegrationTest`, `MrpPoliticaLoteIntegrationTest` y
  `ReportIntegrationTest`). **Corregido**: se agrupan los períodos por año y se consulta el rango
  real de semanas de cada año.
- **HU-16**: el esquema de pedidos es el de `V14` (no el de `sp2-01/02`); se alineó el Java y la
  migración `V15` quedó solo con permisos `PEDIDOS`.
- **Multi-tenant latente (preexistente en `ev-H`)**: el esquema SaaS de `V14` agrega `id_empresa NOT NULL` a diez
  tablas del Sprint 1, pero **solo `Articulo` la mapeaba**. El perfil `postgres` arrancaba
  (`ddl-auto=validate` no detecta columnas que sobran) pero **fallaba al insertar** en BOM,
  almacén, stock, movimientos, calendario y parámetros. **Corregido** con la superclase
  `config/tenant/TenantEntity` (mapea `id_empresa` y lo asigna desde `TenantContext` en
  `@PrePersist`), extendida por `Bom`, `BomDetalle`, `Almacen`, `Ubicacion`, `Stock`,
  `MovimientoInventario`, `CalendarioFabrica`, `ParametroSistema` y `ParametroPlanificacion`.
  Las restricciones únicas de `almacen`, `stock` y `calendario` se alinearon con `V14`
  (`id_empresa` incluido).

## Riesgos y notas

- No mergear a `main` hasta que `staging-main` esté estable: `main` despliega a producción.
- Los `.md` de HU y `docs/sprint-2/guia-integracion-mrp-reportes.md` describen el estado de `bruno`; verifica contra el código
  antes de confiar en ellos.
- `docs/base-de-datos/db2.5.txt` crea más tablas de las que usa el código (RBAC por componente,
  `caja_negra_log`): la bitácora real es `bitacora_auditoria` (`V37`) y los respaldos usan
  `backup_empresa_registro` ampliada en `V38`.
- **`feature/sp2-02` ya está integrada** en `integration/sprint2` con multi-tenant canónico
  (`Long idEmpresa`), esquema de `V14` y permisos `PEDIDOS`.
- **`Martinez` no es mergeable tal cual**: su modelo de tenant (`@ManyToOne Empresa` +
  `security/TenantContext` + claim `idEmpresa`) choca con el de `bruno`/`ev-H`. Portar solo
  `compras` refactorizado.
- La verificación de integración debe hacerse con **perfil `postgres`/Flyway on** para detectar
  colisiones de versiones que el perfil `test` (Flyway off) oculta.
