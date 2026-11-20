# AGENTS.md

NexoMRP: monolito modular (Spring Boot 4 + Angular 22) para planificación de requerimientos
de materiales (MRP). **El idioma de trabajo del proyecto es español**: documentación, commits,
comentarios y respuestas deben ir en español.

> **Estado al 20/11/2026.** `main` es producción y `staging-main` la integración; cada paso a producción es un PR
> `staging-main` → `main`. Están completos el Sprint 1, el Sprint 2, el Sprint Especial (HU-48…54) y el **Sprint 3** (todo el
> alcance que faltaba: compras, producción, lotes, inventario físico, versiones de BOM, KPIs, IA, recepción y push en el celular,
> librería de Python e inglés completo), con manual de usuario, app móvil y datos de demostración. Migraciones hasta `V66`.
> Ver "Qué está hecho" abajo.

## Para retomar el trabajo (personas y asistentes de IA)

1. **Antes de tocar nada**: este archivo y el último registro de cambios,
   [docs/sprint-3/cambios-2026-11-20-sprint-3.md](docs/sprint-3/cambios-2026-11-20-sprint-3.md). Después, el
   capítulo del manual (`docs/manual-usuario/`) de la pantalla que vas a tocar.
2. **Reproduce antes de arreglar y mira la pantalla antes de afirmar**: los fallos del proyecto casi nunca los ven las
   pruebas unitarias. Sigue el skill `verificar-nexomrp` (`.claude/skills/`), con `scripts/verificacion/`.
3. Menú y rutas por **permiso** (`permission` / `permissionGuard`), no por rol fijo: las empresas crean roles propios.
   `roleGuard` solo para administración o plataforma.
4. Si cambias un botón, un texto o un flujo, actualiza el manual y el tema del asistente:
   `backend/src/main/resources/ayuda/web.json` (web) y, si la tarea existe en el celular, `mobile/assets/guia.json`,
   copiándolo sobre `backend/src/main/resources/ayuda/movil.json` (una prueba falla si difieren). Guía en
   `docs/sprint-especial/ayuda/asistente-del-manual.md`.
5. En la interfaz no van etiquetas de proceso ("HU-xx", "Sprint") ni códigos internos: nombres legibles. Un texto nuevo de la
   web también se traduce: `python scripts/i18n/extraer_textos.py --faltan` lista lo que falta y
   `scripts/i18n/agregar_traducciones.py` lo suma a `public/i18n/textos.en.json`.
6. PrimeNG 22: `class`, no `styleClass`, en `p-select` (ver `docs/arquitectura/frontend-guia.md`).
7. Credenciales solo por nombre de variable (`.env.verify.local` es local y está ignorado por git). Anula en las pruebas
   las variables locales que puedan filtrarse (`application-test.yml`). **Excepciones:** la clave pública de las
   empresas de ejemplo (`CLAVE_EJEMPLO`, `scripts/demo/modelo.py`), a pedido del equipo, y la clave de acceso a las
   bitácoras `bitacora-demo-2026` (`BITACORA_CLAVE_ACCESO`, a pedido del Scrum Master); nunca la del Super Admin ni la que
   cifra la bitácora (`BITACORA_CLAVE`).
8. Documenta cada cambio en el `.md` de su módulo (`docs/<sprint>/<módulo>/`) y verifica viendo la pantalla en modo claro y
   oscuro, a 375 y 1280 px, no solo con pruebas.

## Dónde está cada cosa

| Busco | Está en |
|---|---|
| Qué ve el usuario, con los textos reales | `docs/manual-usuario/` (un capítulo por nivel y módulo) |
| Presentar o explicar el proyecto, con cuentas | `docs/entregables/ruta-sprint-2-y-especial.md` |
| Librerías, servicios y herramientas: dónde, para qué y por qué | `docs/entregables/tecnologias-y-servicios.md` |
| Índice técnico | `docs/README.md` |
| Sprint 2 por módulo | `docs/sprint-2/README.md` |
| Sprint Especial por HU | `docs/sprint-especial/README.md` |
| Sprint 3: reparto, tareas y migraciones reservadas | `docs/sprint-3/README.md` |
| Sprint 3 por módulo: compras, producción, lotes e inventario físico, BOM y KPIs, IA, celular, idioma | `docs/sprint-3/<modulo>/` |
| Consola del Super Admin, planes, pagos, ajustes | `docs/sprint-especial/saas/consola-super-admin.md` |
| Reportes, QBE, IA y BI | `docs/sprint-especial/reportes/reportes-avanzados-qbe-bi.md` |
| Respaldos | `docs/sprint-especial/respaldos/hu53-respaldo-y-restauracion.md` |
| Bitácora | `docs/sprint-especial/auditoria/hu50-bitacora-de-auditoria.md` |
| App móvil | `docs/sprint-especial/movil/hu54-app-movil-y-escaneo.md` |
| Empresas y cuentas de ejemplo, recorrido | `docs/sprint-especial/datos-de-demostracion.md` |
| Requisitos del docente y calidad (ISO 25010) | `docs/sprint-especial/verificacion-requisitos-y-calidad.md` |
| Despliegue, secretos y Cloud Run | `docs/despliegue/deploy-gcp.md` |
| Frontend: patrones obligatorios | `docs/arquitectura/frontend-guia.md` |
| Cómo se unificaron las ramas (histórico) | `docs/sprint-2/unificacion-ramas-historico.md` |

## Qué está hecho

| Alcance | Estado |
|---|---|
| Sprint 1 (HU-01…08, 10…13) | Completo. HU-09 (versionado de BOM) excluida por decisión de alcance |
| Sprint 2 (HU-16…23, 25, 37, 38, 40, 42) | Completo, backend y UI |
| Sprint Especial (HU-48…54) | Completo; la librería de Python del requisito 4 (`scripts/analitica/`) se integró en el Sprint 3 y usa la corrida oficial vigente |
| Consola del Super Admin | Empresas, miembros, planes, pagos, ajustes y bitácoras (04/11) |
| Sprint 3 (HU-09, 14, 15, 24, 26–36, 39, 45, 46; requisitos 4 y 5) | Completo y en producción desde el 20/11/2026: órdenes de compra con aprobación, recepción y evaluación; órdenes de producción con liberación, cierre y mermas; lotes FEFO e inventario físico; versiones de BOM; KPIs; simulación comparada; pronóstico, parámetros y anomalías con IA (servicio de Python); recepción y avisos push en el celular; búsqueda con IA ampliada; la web completa en inglés |
| Fuera de alcance | Módulo 7 (CRP), Módulo 11 (Integración), RBAC por componente, RLS de PostgreSQL (comentada en `V14`) |

Lo pendiente con detalle, al final de `docs/sprint-3/cambios-2026-11-20-sprint-3.md`.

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

Servicio de IA (Python 3, FastAPI; HU-34 a HU-36). Sin él el backend calcula lo mismo en Java:

```bash
cd servicio-ia
python -m unittest -v                  # algoritmos, sin dependencias
pip install -r requirements.txt && uvicorn main:app --port 8090   # y ANALITICA_URL=http://localhost:8090 en el backend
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
  `npm test && npm run build` en frontend, `python3 -m unittest` en `servicio-ia/` y `flutter analyze && flutter test` en `mobile/`.
- Las pruebas sobre PostgreSQL (`*PostgresIntegrationTest`) solo corren con
  `NEXOMRP_TEST_POSTGRES_URL`, `…_USERNAME` y `…_PASSWORD` definidas.

## Arquitectura backend

- Paquete raíz `bo.edu.uagrm.nexomrp`. Cada dominio es autocontenido
  (controller / service / modelo / repo / DTO): `auth`, `catalog`, `bom`, `inventory`,
  `settings`, `security`, `system`, `common`, `config`; Sprint 2: `mrp`, `reports`,
  `notification`, `demand`, `compras`; Sprint Especial: `saas`, `config/tenant`, `auditoria`,
  `respaldos` y `common/almacenamiento` (archivos locales o Google Cloud Storage); `costos` (costo
  unitario con precio de proveedor y BOM, para la clase ABC y el valor del inventario). Sprint 3: `compras/orden`
  (órdenes de compra y recepciones), `produccion`, `inventory/fisico` (inventario físico), `ia` (pronóstico, parámetros y
  anomalías, con el servicio `servicio-ia/` o `AlgoritmosLocales`) y `notification/push` (Firebase Cloud Messaging).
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
- **IA**: `QbeTraductorIa` traduce frases a consultas validadas con un modelo compatible con OpenAI
  (`ASISTENTE_IA_ENDPOINT`, `ASISTENTE_IA_API_KEY`, `ASISTENTE_IA_MODELO`; en local, Groq en `.env.verify.local`); nunca
  genera SQL. Sin clave o si falla, responde el intérprete local.
- Interceptores de plan: `SuscripcionInterceptor` (402 sin suscripción activa) y
  `PlanModuleInterceptor` (403 si el plan no incluye el módulo; `/api/compras` → `PROVEEDORES`, `/api/produccion` →
  `PRODUCCION_BASICA`, `/api/ia` → `REPORTES_IA`).
- **Avisos push** (HU-46): `FCM_PROYECTO` (lo toma el despliegue de `mobile/android/app/google-services.json`, que se versiona: solo
  trae identificadores públicos). En Cloud Run el token sale de la cuenta de servicio; en local, `PUSH_TOKEN_ACCESO` con
  `gcloud auth print-access-token`. Destinatarios por permiso, nunca por nombre de rol.
- Convenciones de código: `.editorconfig` (Java 4 espacios, resto 2). Prettier del frontend:
  `printWidth 100`, `singleQuote`. Commits `feat(mrp): ...`, `fix(users): ...`, `docs: ...`.
- Frontend: colores con los tokens del tema (`text-ink`, `bg-card`, `border-line`, `bg-brand`…), nunca
  fijos (`text-[#0F172A]`): así siguen el color de la empresa y el modo oscuro
  (`docs/arquitectura/frontend-guia.md`, sección 12). Las etiquetas del menú se traducen como
  `MENU.<etiqueta>` en `public/i18n/es.json` y `en.json`.

## Flujo git

- `main`: producción; cada push dispara `deploy-gcp.yml` (Google Cloud Run + Cloud SQL).
- `staging-main`: integración del sprint; sus push y los PR hacia ella disparan el CI.
- Ramas de trabajo: `feature/sp-XX-descripcion`, `fix/descripcion`.
- No versionar `.env`, `license.ts` ni `backend/data/`.

> `ci.yml` prueba backend y web, salvo que solo cambien documentos, scripts o la app. `ci-movil.yml` prueba la app solo si
> cambia, y en los push publica el APK como artefacto `nexomrp-movil-apk`. Ambos también corren a mano. El PR `staging-main` →
> `main` muestra la corrida del push.
>
> **El cupo de Actions es limitado** ([deploy-gcp.md](docs/despliegue/deploy-gcp.md#cupo-de-github-actions)): sin método de
> pago, al agotarlo no corre nada, tampoco el despliegue. Al sincronizar `staging-main` con `main`, pon `[skip ci]` en el mensaje
> del merge, y no repitas un recorrido sin motivo.

Flujos a mano en GitHub Actions: **Datos de demostración** (`datos-demo.yml`) y **Recorrido de la web** (`e2e-web.yml`).
