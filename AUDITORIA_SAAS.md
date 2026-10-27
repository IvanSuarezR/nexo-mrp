# Auditoría SaaS — NexoMRP

**Proyecto:** NexoMRP (Spring Boot 4 + Hibernate 7 + Angular + PostgreSQL 16)
**Rama auditada:** `ev-H`, HEAD `4ebc9d5`
**Rama de respaldo:** `respaldo-antes-de-v24` (mismo commit)
**Fecha de auditoría:** 2026-10-25/26
**Alcance:** cambios no integrados de SaaS, suscripciones, pagos, multi-tenant, consola SUPER_ADMIN, frontend y despliegue.
**Modalidad:** auditoría de solo lectura sobre el repositorio. El presente informe se crea a pedido del usuario.

> **Nota importante sobre la evidencia HTTP:** para poder probar los flujos QR/transferencia se amplió **solo en la BD desechable de auditoría** (`nexo-audit-pg-readonly`) la columna `suscripcion_empresa.estado` a `VARCHAR(30)`. Esa alteración **no forma parte del proyecto** y no debe interpretarse como un fix aplicado. El código y las migraciones del repositorio siguen teniendo `VARCHAR(20)` y el defecto crítico sigue vigente. También se insertó un usuario SUPER_ADMIN de prueba en esa BD desechable para ejecutar el PATCH de la consola.

---

## 1. Resumen ejecutivo (5 líneas)

- El backend SaaS no puede completar registros ni upgrades QR/transferencia: `estado` mide 20 caracteres y `PENDIENTE_VERIFICACION` tiene 22; devuelve 409 con detalle SQL y 13 tests fallan.
- `V25` no normaliza las referencias nuevas: `ABC123` y `abc123` se aceptan como comprobantes distintos; la normalización solo se aplica a los datos existentes.
- El diseño QR/transferencia está dividido: código, frontend e interceptor usan `PENDIENTE_VERIFICACION`, mientras README y tests esperan `ACTIVA`; al corregir la longitud persistirían 9 fallos.
- El upgrade QR cambia plan y fechas antes de aprobar, bloquea el acceso y no deja auditoría (`caja_negra_log=0`); reactivar una suscripción vencida deja `ACTIVA`/`APROBADO` pero sigue devolviendo 402.
- El frontend no compila (`NG5002` y método `aprobarComprobante` inexistente), el deploy GCP no configura Stripe ni SUPER_ADMIN y el fallback de planes de `landing.ts` tiene los IDs invertidos.

---

## 2. Alcance, método y limitaciones

### 2.1 Alcance

Se revisaron los cambios no integrados que afectan a:

- Migraciones Flyway `V20` a `V25` y esquema PostgreSQL.
- Entidades, repositorios, servicios y controladores del paquete `saas`.
- Interceptor de suscripción y resolución multi-tenant.
- Seguridad: `SecurityConfig`, roles, usuarios, SUPER_ADMIN.
- Frontend SaaS: registro público, landing, pago, suscripción, upgrade y consola de tenants.
- Pruebas backend y frontend.
- Configuración de despliegue: Docker Compose, `.env.example`, workflow GCP.

### 2.2 Método

1. Lectura de código con `git diff` y archivos completos.
2. Ejecución de pruebas backend con perfil `test` (H2).
3. Ejecución de pruebas/build frontend.
4. Levantamiento de PostgreSQL 16 real con perfil `postgres` y Flyway activo.
5. Validación de endpoints con `curl`.
6. Consultas directas a PostgreSQL para confirmar estados, constraints e índices.
7. Simulación controlada en BD desechable para los flujos que el defecto de longitud impide probar.

### 2.3 Entorno

| Elemento | Versión / valor |
|---|---|
| Java | 25.0.4.1 (Eclipse Adoptium) |
| Node | v24.18.0 |
| npm | 11.16.0 |
| PostgreSQL | 16.15 en contenedor |
| Backend de auditoría | `http://localhost:18080`, perfil `postgres`, `STRIPE_MOCK_ENABLED=true` |
| Contenedor BD auditoría | `nexo-audit-pg-readonly`, puerto 5434 |
| Base de datos | `nexomrp`, usuario `nexomrp` |

### 2.4 Limitaciones

- El frontend no compila; no se pudieron ejecutar pruebas runtime ni build de producción.
- El flujo QR real no se pudo completar con el esquema sin alterar; se simuló en BD desechable.
- No se ejecutó un deploy real a Google Cloud Run.
- No se probó Stripe Sandbox real; solo el modo simulado.
- No existen endpoints de rechazo de comprobante ni de transición inválida; no se pudieron probar.
- No se probaron concurrencia, doble submit ni múltiples instancias.
- La migración `V25` con datos preexistentes se validó con SQL manual, no aplicando Flyway sobre una copia.

---

## 3. Hallazgos

### 3.1 Tabla resumen

| ID | Severidad | Hallazgo | Evidencia principal | Estado |
|---|---|---|---|---|
| H-01 | CRÍTICO | `estado` `VARCHAR(20)` vs `PENDIENTE_VERIFICACION` (22). Todo registro QR/transferencia y upgrade QR falla al guardar. | `SuscripcionEmpresa.java:39`; `V24__suscripcion_estados_check.sql:8-11`; `psql \d suscripcion_empresa`; 13 fallos de tests | CONFIRMADO |
| H-02 | CRÍTICO | El deploy GCP no define `STRIPE_*`; con defaults el backend no arranca. Tampoco define `SUPER_ADMIN_PASSWORD`, por lo que no se crea la consola SUPER_ADMIN. | `deploy-gcp.yml:179-180`; `application.yml:47-51`; `StripePaymentService.java:49-52`; `RolBaseInitializer.java:39-43` | CONFIRMADO por código/config; no ejecutado en GCP |
| H-03 | CRÍTICO | El frontend no compila: `</div>` extra en la tabla de tenants y método `aprobarComprobante` inexistente. | `tenants-dashboard.ts:154`; `:128`; `frontend-build.log` `NG5002`/`NG8113` | CONFIRMADO |
| H-04 | ALTO | `V25` crea índice único sobre referencia cruda y el servicio solo hace `trim()`; no pasa a mayúsculas. Las variantes de caso se aceptan como comprobantes distintos. | `V25:4-5`; `SaasService.java:248`; `SaasService.java:219-220`; HTTP `ABC123` 201 y `abc123` 201 | CONFIRMADO |
| H-05 | ALTO | Contradicción de diseño QR/transferencia: backend/UI/interceptor usan `PENDIENTE_VERIFICACION`; README y tests esperan `ACTIVA`. | `SaasService.java:314-317`; `SuscripcionInterceptor.java:91-96`; `README.md:70`; `SaasIntegrationTest:179,530,713` | CONFIRMADO |
| H-06 | ALTO | El upgrade QR/transferencia cambia plan, resetea fechas y bloquea al tenant antes de aprobar. | `SaasService.java:302-318`; HTTP upgrade QR: plan 2, pending, `/api/almacenes` 402 | CONFIRMADO (BD desechable) |
| H-07 | ALTO | La aprobación es un PATCH genérico: no hay endpoint de aprobar/rechazar, no persiste auditoría y no extiende `fechaFin`. Reactivar una vencida deja `ACTIVA`/`APROBADO` pero sigue 402. | `SaasService.java:138-155`; `caja_negra_log=0`; HTTP PATCH 204 y luego 402 con `fechaFin=2025-01-01` | CONFIRMADO |
| H-08 | ALTO | `crear-intent` es público y sin rate limit; con `STRIPE_MOCK_ENABLED=true` se pueden obtener planes pagos gratis; `mockIntents` es un mapa en memoria sin límite ni TTL. | `SecurityConfig.java:51`; `StripePaymentService.java:34,66-70`; `compose.yaml:32` | CONFIRMADO por código; no probado en producción |
| H-09 | ALTO | Los errores de integridad devuelven el mensaje SQL/columna al cliente. | `ApiExceptionHandler.java:62,70`; 409 con `ERROR: value too long for type character varying(20)` | CONFIRMADO |
| H-10 | MEDIO | Una suscripción pago con `fechaFin=NULL` se considera perpetua y nunca vence. | `SuscripcionInterceptor.java:59-69`; HTTP 200 con plan pago y `fechaFin=NULL` | CONFIRMADO |
| H-11 | MEDIO | Reactivación incompleta: el backend acepta `ACTIVA` pero no ajusta fechas; la UI solo ofrece “Reactivar” para `SUSPENDIDA`/`CANCELADA`, no para `VENCIDA`. | `SaasService.java:147-151`; `tenants-dashboard.ts:260-262`; HTTP 204 + 402 | CONFIRMADO |
| H-12 | MEDIO | El fallback de `landing.ts` usa IDs invertidos respecto de la BD: GRATIS=1, BASICO=2, INTERMEDIO=3, AVANZADO=4; la BD real es BASICO=1, INTERMEDIO=2, AVANZADO=3, GRATIS=4. | `landing.ts:696,715,733,752`; `SELECT id_plan,nombre...`; `landing.ts:823-830` | CONFIRMADO por código/DB; no ejecutado en navegador |
| H-13 | MEDIO | Límites inconsistentes: UI free dice 2 usuarios vs backend 1; fallback 2/5/15/50 usuarios y 50/300/1500/10000 artículos vs 1/3/8/20 y 50/200/1000/5000. | `registro-empresa.ts:863`; `landing.ts:700,719,737,756`; `SELECT ... max_usuarios` | CONFIRMADO |
| H-14 | MEDIO | El diálogo de upgrade muestra “Plan actualizado” y cierra aunque la respuesta sea `PENDIENTE_VERIFICACION`; el plan ya cambió en el backend. | `upgrade-plan-dialog.ts:266-274`; `SaasService.java:314-318` | CONFIRMADO por código |
| H-15 | MEDIO | Tras un registro QR el frontend navega al dashboard sin avisar que queda pendiente; el 402 se muestra como “plan vencido”. | `registro-empresa.ts:1203-1206`; `auth.interceptor.ts:47-57` | CONFIRMADO |
| H-16 | MEDIO | El mapa de intents simulados crece sin límite (posible agotamiento de memoria). | `StripePaymentService.java:34,70` | CONFIRMADO por código |
| H-17 | BAJO | Hay dos criterios de selección de suscripción: interceptor usa `fechaFin DESC NULLS FIRST`; el PATCH usa `id DESC`. Con una fila por empresa no impacta; con históricas puede aprobar/leer otra fila. | `SuscripcionEmpresaRepository.java:16-32`; `SaasService.java:143,273,553` | PROBABLE/latente |
| H-18 | BAJO | El DTO backend acepta `PENDIENTE_VERIFICACION` en el PATCH, pero el tipo frontend no lo permite; la UI no puede fijar ese estado. | `SaasDtos.java:190-199`; `saas.models.ts:109-110` | CONFIRMADO |
| H-19 | BAJO | Al suspender/cancelar no se limpia `estadoPago`; un pago aprobado puede quedar `APROBADO` con estado `SUSPENDIDA`/`CANCELADA`. | `SaasService.java:147-150` | CONFIRMADO por código |

### 3.2 Detalle de hallazgos críticos y altos

#### H-01 — Longitud de `estado` (CRÍTICO)

**Descripción.** La entidad y la migración original definen `estado` como `VARCHAR(20)`. El valor `PENDIENTE_VERIFICACION` tiene 22 caracteres. `V24` amplía el CHECK para permitir ese valor, pero no amplía la columna.

**Evidencia.**

- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/SuscripcionEmpresa.java:39`:
  `@Column(name = "estado", nullable = false, length = 20)`
- `backend/src/main/resources/db/migration/V24__suscripcion_estados_check.sql:8-11`: solo `DROP CONSTRAINT` y `ADD CONSTRAINT ... CHECK (estado IN (... 'PENDIENTE_VERIFICACION'))`.
- `psql \d suscripcion_empresa` en PostgreSQL 16: `estado character varying(20) not null`.
- H2: `Value too long for column "estado CHARACTER VARYING(20)": "'PENDIENTE_VERIFICACION' (22)"`.
- PostgreSQL: `ERROR: value too long for type character varying(20)`.
- Respuesta HTTP 409 con `details` que incluye el error SQL.
- `SaasIntegrationTest`: 27 tests, 13 fallos, todos por esta causa.

**Impacto.** Ningún registro con plan pago mediante QR o transferencia puede completarse. Ningún upgrade a plan pago mediante QR/transferencia puede completarse. El flujo de aprobación no puede ni siquiera iniciarse porque la suscripción no se guarda.

**Recomendación.** Ampliar la columna a `VARCHAR(30)` o más, actualizar `@Column(length = 30)` y crear una migración nueva (`V26`) si `V24` ya fue aplicada. No editar una migración aplicada. Añadir prueba de integración que registre QR y confirme 201 y `PENDIENTE_VERIFICACION`.

#### H-02 — Deploy GCP sin Stripe ni SUPER_ADMIN (CRÍTICO)

**Descripción.** El workflow de despliegue usa `--set-env-vars` con `SPRING_PROFILES_ACTIVE`, `DB_URL`, `DB_USERNAME`, `NEXO_ADMIN_EMAIL` y `CORS_ALLOWED_ORIGINS`, y `--set-secrets` con DB/JWT/admin. No define `STRIPE_SECRET_KEY`, `STRIPE_PUBLIC_KEY`, `STRIPE_MOCK_ENABLED` ni `SUPER_ADMIN_EMAIL/PASSWORD`.

**Evidencia.**

- `.github/workflows/deploy-gcp.yml:179-180`.
- `backend/src/main/resources/application.yml:47-51`:
  - `secret-key: ${STRIPE_SECRET_KEY:sk_test_mock}`
  - `public-key: ${STRIPE_PUBLIC_KEY:pk_test_mock}`
  - `mock-enabled: ${STRIPE_MOCK_ENABLED:false}`
- `StripePaymentService.java:49-52`: si `!simulated` y la clave pública es `pk_test_mock`, lanza `IllegalStateException`.
- `RolBaseInitializer.java:39-43`: si `SUPER_ADMIN_PASSWORD` está vacía, solo registra un warning y no crea el SUPER_ADMIN.

**Impacto.** El backend desplegado con los valores por defecto no arranca. Si por alguna razón arrancara con mock, se podrían obtener planes pagos gratis. Sin `SUPER_ADMIN_PASSWORD`, no existe consola de administración SaaS en producción.

**Recomendación.** Configurar las claves Stripe como secrets/variables del workflow, con `STRIPE_MOCK_ENABLED=false` en producción, y `SUPER_ADMIN_EMAIL`/`SUPER_ADMIN_PASSWORD` como secrets. Añadir smoke test post-deploy: health, login SUPER_ADMIN y pago de prueba.

#### H-03 — Frontend no compila (CRÍTICO)

**Descripción.** `tenants-dashboard.ts` tiene un `</div>` de más y llama a `aprobarComprobante(tenant)` sin definir el método.

**Evidencia.**

- `frontend/src/app/features/saas/admin/tenants-dashboard/tenants-dashboard.ts:154` (`</div>` extra).
- `:128` (`(click)="aprobarComprobante(tenant)"`).
- `frontend-build.log` y `frontend-test.log`: `NG5002: Unexpected closing tag "div"`, cascada en `td`, `tr`, `tbody`, `table`; `NG8113: All imports are unused`.
- `npm test` y `npm run build` terminan con EXIT=1.

**Impacto.** No se puede construir ni desplegar el frontend. Tampoco se pueden ejecutar las pruebas de frontend. El botón “Aprobar comprobante” nunca podría funcionar.

**Recomendación.** Eliminar el `</div>` sobrante, implementar `aprobarComprobante` (PATCH a `ACTIVA` o endpoint dedicado), limpiar imports no usados y volver a ejecutar `npm test && npm run build`.

#### H-04 — `V25` no normaliza nuevas referencias (ALTO)

**Descripción.** `V25` normaliza los datos existentes con `UPPER(TRIM(referencia_pago))` y crea un índice único sobre la referencia cruda. El servicio solo hace `trim()` y el patrón permite minúsculas. Por tanto, las nuevas referencias no se normalizan y el índice no impide variantes de caso.

**Evidencia.**

- `backend/src/main/resources/db/migration/V25__suscripcion_comprobante_unico.sql:4-5`: el comentario afirma que el servicio normaliza a mayúsculas; es falso.
- `SaasService.java:248`: `String referencia = comprobante == null ? "" : comprobante.trim();`
- `SaasService.java:219-220`: `COMPROBANTE = ^[A-Za-z0-9][A-Za-z0-9-]{5,59}$` (permite minúsculas).
- `SaasService.java:253`: `existsByReferenciaPago(referencia)` compara exacto.
- HTTP en BD desechable: alta con `ABC123` → 201; alta con `abc123` en otra empresa → 201; alta exacta con `ABC123` → 409.

**Impacto.** Un mismo comprobante bancario puede usarse varias veces cambiando mayúsculas/minúsculas. Además, la migración `V25` puede fallar en una base existente si ya hay variantes de caso, porque el `UPDATE ... UPPER(TRIM(...))` colisiona con el índice único.

**Recomendación.** Normalizar en el servicio (`trim().toUpperCase(Locale.ROOT)`) antes de validar y guardar; crear un índice único sobre `UPPER(TRIM(referencia_pago))` o una columna normalizada; en la migración, detectar colisiones y resolverlas antes de crear el índice. Añadir pruebas de caso exacto y variantes.

#### H-05 — Contradicción del diseño QR/TRANSFERENCIA (ALTO)

**Descripción.** El backend guarda `estado=PENDIENTE_VERIFICACION` y `estadoPago=PENDIENTE_VERIFICACION` para QR/transferencia. El interceptor bloquea con 402 hasta que se apruebe. El frontend muestra el estado y el botón “Aprobar comprobante”. Sin embargo, `README.md` dice que la suscripción “queda activa con estado de pago PENDIENTE_VERIFICACION” y varios tests esperan `estado=ACTIVA`.

**Evidencia.**

- `SaasService.java:314-317`: `estadoUpgrade = ... ? "PENDIENTE_VERIFICACION" : "ACTIVA"`.
- `SuscripcionInterceptor.java:91-96`: 402 con código `SUSCRIPCION_PENDIENTE_VERIFICACION`.
- `README.md:70`: “La suscripción queda activa con estado de pago `PENDIENTE_VERIFICACION`”.
- `SaasIntegrationTest`: `registroFeliz` (`:179`), 6 casos de `registroPlanesDePago` (`:713`) y `miSuscripcion` (`:530`) esperan `ACTIVA` tras QR.

**Impacto.** No está claro si el pago QR debe dar acceso inmediato o quedar pendiente. La implementación real (backend/interceptor/UI) apuesta por aprobación pendiente; los tests y la documentación no. Al corregir H-01, esos tests fallarán y el equipo podría “arreglarlos” debilitando la regla de negocio.

**Recomendación.** Decidir explícitamente el diseño. Si se mantiene aprobación pendiente: actualizar README y tests para esperar `PENDIENTE_VERIFICACION`, y probar 402 en rutas de negocio. Si se decide acceso inmediato: cambiar el backend y el interceptor, pero entonces el botón “Aprobar comprobante” y el estado pending dejan de tener sentido.

#### H-06 — Upgrade QR cambia el plan antes de aprobar (ALTO)

**Descripción.** `actualizarPlan` valida el pago, pero luego cambia el plan, la periodicidad, `fechaInicio`, `fechaFin`, `montoPagado`, método y referencia, y guarda. Para QR/transferencia deja `estado=PENDIENTE_VERIFICACION`. El tenant queda bloqueado y ya figura en el plan nuevo aunque no haya pagado/aprobado.

**Evidencia.**

- `SaasService.java:302-318`: asignación de plan/fechas/estado antes del `save`.
- HTTP en BD desechable: empresa free 7, `POST /api/saas/upgrade` con plan 2, QR `UPG-0001` → 200 con `estado=PENDIENTE_VERIFICACION`, plan INTERMEDIO, `fechaInicio=2026-10-25`, `fechaFin=2026-11-25`.
- `/api/almacenes` con el token del tenant → 402 mientras está pendiente.
- La suscripción ya tenía `id_plan=2` antes de cualquier aprobación.

**Impacto.** Un tenant puede “mejorar” de plan sin pagar; el plan anterior se pierde; el período pagado empieza a correr antes de la aprobación; si el comprobante se rechaza, no hay rollback. Además, un upgrade pendiente bloquea el acceso al plan que sí estaba activo.

**Recomendación.** Modelar el upgrade como solicitud pendiente separada (tabla/columnas de “plan solicitado”, “periodo solicitado”, “referencia”, “fecha de solicitud”). No tocar la suscripción vigente hasta la aprobación. Al aprobar, aplicar plan/fechas; al rechazar, descartar la solicitud. Añadir pruebas de que el plan y el acceso actuales no cambian durante la revisión.

#### H-07 — Aprobación sin auditoría y sin extensión de fechas (ALTO)

**Descripción.** No existe un endpoint dedicado de aprobar/rechazar. La consola usa `PATCH /api/saas/superadmin/tenants/{id}/estado` con `{nuevoEstado, motivo}`. `cambiarEstadoTenant` actualiza el estado, pone `estadoPago=APROBADO` si el nuevo estado es `ACTIVA`, guarda y solo escribe un `LOGGER.info`. No persiste quién aprobó, cuándo ni el motivo. Tampoco ajusta `fechaInicio`/`fechaFin`.

**Evidencia.**

- `SaasService.java:138-155`: método transaccional a nivel de clase (no “sin transacción”), pero sin inserción en `caja_negra_log`.
- `caja_negra_log`: `count(*) = 0` después de aprobar la empresa 6.
- HTTP: PATCH empresa 6 a `ACTIVA` → 204; DB `estado=ACTIVA`, `estadoPago=APROBADO`; `/api/almacenes` → 200.
- HTTP: empresa 7 se puso en BD `VENCIDA`, plan INTERMEDIO, `fechaFin=2025-01-01`; PATCH a `ACTIVA` → 204; DB `estado=ACTIVA`, `estadoPago=APROBADO`, `fechaFin` seguía `2025-01-01`; `/api/almacenes` → 402 `SUSCRIPCION_INACTIVA`.

**Impacto.** La aprobación no es auditable. Un tenant puede quedar `ACTIVA`/`APROBADO` pero sin acceso por fecha vencida. La UI de “Reactivar” no resuelve el problema. No hay forma de rechazar formalmente un comprobante ni de registrar el motivo.

**Recomendación.** Crear endpoints/acciones explícitas `aprobar` y `rechazar`; en una sola transacción: cambiar estado, ajustar fechas si corresponde, registrar en `caja_negra_log` (`empresa_id`, `usuario_id`, `accion`, `motivo`, `fecha`, estado anterior/nuevo) y devolver el resultado. Para reactivar una vencida, exigir nuevo período/pago o extender `fechaFin` de forma explícita. Probar aprobación, rechazo, reactivación vencida y auditoría.

#### H-08 — Pagos simulados/públicos y rate limiting (ALTO)

**Descripción.** `POST /api/saas/pagos/crear-intent` es público (`permitAll`). No hay rate limiting. Si `STRIPE_MOCK_ENABLED=true`, el servicio crea intents simulados en un `ConcurrentHashMap`; con esos IDs se puede registrar una empresa con TARJETA y obtener un plan pago sin cargo real. El mapa no tiene límite, TTL ni limpieza.

**Evidencia.**

- `SecurityConfig.java:51`: `/api/saas/pagos/crear-intent` en `permitAll`.
- `StripePaymentService.java:34`: `ConcurrentMap<String, MockIntent> mockIntents`.
- `:66-70`: creación del intent mock.
- `compose.yaml:32`: `STRIPE_MOCK_ENABLED: ${STRIPE_MOCK_ENABLED:-true}`.
- `README.md:60`: el ejemplo Docker inicia Stripe simulado.
- No hay rate limiter en el controller ni en el servicio.

**Impacto.** Si el modo mock se habilita en un entorno público, cualquiera puede obtener planes pagos gratis. Aunque no se habilite, el endpoint público sin rate limit permite crear intents de forma masiva y consumir memoria (mock) o cuota de Stripe (real).

**Recomendación.** No habilitar mock en producción; rate limit por IP/email en `crear-intent` e `info-qr`; TTL y tamaño máximo para `mockIntents`; validar que el email del intent coincida con el email de registro (hoy se usa como owner). Añadir pruebas de rate limit y de que mock no está activo en perfil `postgres`/producción.

#### H-09 — Fuga de información SQL en respuestas (ALTO)

**Descripción.** `ApiExceptionHandler` usa el mensaje de la causa más específica (`cause.getMessage()`) como `details` en las respuestas 400/409. En el fallo de longitud se devolvió el error SQL completo, incluyendo columna y tipo.

**Evidencia.**

- `ApiExceptionHandler.java:62`: `rawMessage = cause != null ? cause.getMessage() : exception.getMessage();`
- `:70`, `:80`, `:90`, `:100`, `:108`: `List.of(rawMessage)`.
- Respuesta 409 observada: `"details":["ERROR: value too long for type character varying(20)"]`.

**Impacto.** Exposición de nombres de columnas, constraints y detalles internos de la base. Facilita enumeración y diagnóstico a un atacante.

**Recomendación.** No devolver `rawMessage` al cliente; registrar el detalle en logs y devolver un mensaje genérico. Añadir prueba de que un 409 no contiene `ERROR:`, `varying`, nombres de tabla/columna ni SQL.

---

## 4. Comportamiento del interceptor de suscripción

### 4.1 Implementación

`SuscripcionInterceptor` se registra para `/api/**` después de `TenantInterceptor` en `WebMvcTenantConfig.java:23-26`. Por tanto, cuando corre, `TenantContext` ya está resuelto.

Rutas exentas (`SuscripcionInterceptor.java:80-86`):

- `/api/auth/`
- `/api/saas/`
- `/actuator/`
- `/error`
- `/h2-console`

Además, SUPER_ADMIN está exento (`:40-42`) y `tenantId=null` permite el paso (`:44-48`).

### 4.2 Matriz de estados

| Estado / condición | `fechaFin` | Plan | Resultado | Código | Evidencia |
|---|---|---|---|---|---|
| Sin suscripción | — | — | 402 | `SUSCRIPCION_INACTIVA` | `SuscripcionInterceptor.java:50-53` (código; no HTTP) |
| `SUSPENDIDA` | cualquiera | cualquiera | 402 | `SUSCRIPCION_INACTIVA` | HTTP empresa 3 |
| `VENCIDA` | 2025-01-01 | INTERMEDIO | 402 | `SUSCRIPCION_INACTIVA` | HTTP empresa 7 |
| `CANCELADA` | cualquiera | cualquiera | 402 | `SUSCRIPCION_INACTIVA` | Código `:60-74`; no HTTP |
| `PENDIENTE_VERIFICACION` | 2026-11-25 | INTERMEDIO | 402 | `SUSCRIPCION_PENDIENTE_VERIFICACION` | HTTP empresa 6 |
| `ACTIVA` | futura | pago | 200 | — | HTTP tras aprobar empresa 6 |
| `ACTIVA` | 2025-01-01 | pago | 402 | `SUSCRIPCION_INACTIVA` | HTTP |
| `ACTIVA` | `NULL` | pago | 200 | — | HTTP (hueco H-10) |
| `ACTIVA` | pasada/null | GRATIS | 200 | — | HTTP pasada; null por código |
| `SUPER_ADMIN` | — | — | exento | — | `:40-42`; consola HTTP 200 |
| `/api/saas/**`, `/api/auth/**`, `/actuator/**` | — | — | exento | — | `:80-86`; `mi-suscripcion` 200 con pending |
| `tenantId=null` | — | — | permite | — | `:44-48`; no HTTP |

### 4.3 Observaciones

- El plan GRATIS nunca vence (`:65-67`), incluso si `fechaFin` está en el pasado. Es intencional, pero conviene probarlo.
- Una suscripción pago con `fechaFin=NULL` se considera perpetua (`:65-67`). Es un hueco latente: no debería ser posible salvo datos manipulados o una migración defectuosa.
- El interceptor usa `findTopByEmpresaIdOrderByFechaFinDesc` con `NULLS FIRST` (`SuscripcionEmpresaRepository.java:24-30`). Si una empresa tuviera una suscripción gratuita histórica con `fechaFin=NULL` y una paga vigente, elegiría la gratuita. Hoy hay una fila por empresa; es un riesgo latente.
- `cambiarEstadoTenant` usa `findFirstByEmpresaIdOrderByIdDesc` (`SaasService.java:143`), distinto criterio que el interceptor. Con múltiples filas, la aprobación podría aplicarse a una fila y el interceptor leer otra.

---

## 5. Métodos de pago y ciclo de suscripción

### 5.1 Matriz de métodos

| Método / acción | Estado inicial | `estadoPago` | `fechaFin` | Acceso | Evidencia |
|---|---|---|---|---|---|
| TARJETA | `ACTIVA` | `PAGADO` | +1 mes/+1 año | 200 | `SaasService.java:236-246`; test `upgradePlan` |
| QR | `PENDIENTE_VERIFICACION` | `PENDIENTE_VERIFICACION` | +1 mes/+1 año | 402 | HTTP con BD desechable `VARCHAR(30)` |
| TRANSFERENCIA | `PENDIENTE_VERIFICACION` | `PENDIENTE_VERIFICACION` | +1 mes/+1 año | 402 | Código `:247-261`; no HTTP separado |
| GRATIS | `ACTIVA` | `null` | `null` | 200 | BD/test; `metodoPago=GRATIS_PERMANENTE` |
| Upgrade QR | `PENDIENTE_VERIFICACION` | `PENDIENTE_VERIFICACION` | reset +1 mes | 402; plan ya cambiado | HTTP `UPG-0001` |
| PATCH `ACTIVA` | `ACTIVA` | `APROBADO` | sin cambio | 200 si futura; 402 si pasada | HTTP 204 y luego 402 |
| Comprobante exacto duplicado | — | — | — | 409 | HTTP `ABC123` repetido |
| Variante de caso | — | — | — | 201 | HTTP `ABC123` y `abc123` |

### 5.2 Registro de empresa

- `registrarEmpresa` (`SaasService.java:383-532`) corre con `@Transactional(propagation = NOT_SUPPORTED)` y usa `TransactionTemplate` para la persistencia principal.
- Plan GRATIS: `fechaFin=null`, `monto=0`, `metodoPago=GRATIS_PERMANENTE`, `periodicidad=MENSUAL`, `estado=ACTIVA`. Ignora método/referencia del request.
- Plan pago: calcula `fechaFin` desde `LocalDate.now()` (mes/año), valida el pago y crea la suscripción.
- QR/TRANSFERENCIA: `estado= PENDIENTE_VERIFICACION` y `estadoPago=PENDIENTE_VERIFICACION`.
- TARJETA: `estado=ACTIVA`, `estadoPago=PAGADO`.
- La validación de duplicados de NIT/email se hace antes del insert; las constraints únicas de BD son la última defensa. Una colisión concurrente produce 409 con SQL (H-09).
- `codigoEmpresa`/`dominioSlug` se generan con sufijos de `System.currentTimeMillis()` si ya existen; no hay reintento ante colisión.

### 5.3 Upgrade de plan

- `actualizarPlan` (`SaasService.java:266-321`) exige contexto de empresa y que el nuevo plan sea de nivel superior.
- Valida el pago con el mismo `validarPago` del registro.
- Cambia plan, periodicidad, monto, método, `paymentIntentId`, `referenciaPago`, `estadoPago`, `fechaInicio` y `fechaFin` **antes** de cualquier aprobación.
- Para QR/TRANSFERENCIA deja `estado=PENDIENTE_VERIFICACION` y bloquea el acceso.
- No guarda una solicitud separada ni el plan anterior; no hay rollback si se rechaza.
- El frontend `upgrade-plan-dialog.ts:266-274` muestra “Plan actualizado” y cierra aunque el estado sea pending.

### 5.4 Aprobación y rechazo

- No hay endpoint específico. Se usa `PATCH /api/saas/superadmin/tenants/{id}/estado`.
- `CambiarEstadoTenantRequest` admite `ACTIVA`, `VENCIDA`, `CANCELADA`, `SUSPENDIDA`, `PENDIENTE_VERIFICACION` (`SaasDtos.java:190-199`).
- El frontend solo permite `ACTIVA`/`SUSPENDIDA` en la práctica (`tenants-dashboard.ts:260-262`), y para `VENCIDA` muestra “Suspender”, no “Reactivar”.
- Al pasar a `ACTIVA` se pone `estadoPago=APROBADO`, pero no se ajustan fechas ni se registra auditoría.
- Al pasar a `SUSPENDIDA`/`CANCELADA`/`VENCIDA` no se limpia `estadoPago`.

---

## 6. Migraciones y esquema

### 6.1 Secuencia

`V1` a `V25` sin duplicados ni saltos. Flyway validó 25 migraciones en PostgreSQL 16 (`Successfully validated 25 migrations`).

### 6.2 Migraciones relevantes

| Versión | Contenido | Observación |
|---|---|---|
| `V11__sprint2_5_saas.sql` | Crea `suscripcion_empresa.estado VARCHAR(20) CHECK (...)`, `fecha_fin NOT NULL`, tablas SaaS, roles y permisos. | Origen del límite de 20. |
| `V20__sprint2_5_planes_precios_periodicidad.sql` | Agrega precios anuales, periodicidad, hace `fecha_fin` nullable, renombra planes y siembra datos. | `fecha_fin` nullable habilita GRATIS. |
| `V21__stripe_payment_intent_suscripcion.sql` | `payment_intent_id` + índice único parcial. | Evita reutilizar intents. |
| `V22__suscripcion_referencia_pago.sql` | `referencia_pago VARCHAR(100)`, `estado_pago VARCHAR(30)`. | `estado_pago` ya soporta pending. |
| `V23__rol_tenant_partial_indexes.sql` | Índices parciales de roles por empresa/sistema. | Resuelve unicidad de roles custom. |
| `V24__suscripcion_estados_check.sql` | Amplía CHECK para `CANCELADA` y `PENDIENTE_VERIFICACION`. | **No amplía la longitud de `estado`.** |
| `V25__suscripcion_comprobante_unico.sql` | Normaliza datos viejos y crea índice único. | **No normaliza inserts nuevos; comentario falso sobre el servicio.** |

### 6.3 Esquema real de `suscripcion_empresa`

- `estado character varying(20) not null`.
- `fecha_fin date` nullable.
- `periodicidad character varying(20) not null default 'MENSUAL'`.
- `metodo_pago character varying(50)`.
- `referencia_pago character varying(100)`.
- `estado_pago character varying(30)`.
- `payment_intent_id character varying(100)`.
- CHECK de estado: `ACTIVA`, `SUSPENDIDA`, `VENCIDA`, `CANCELADA`, `PENDIENTE_VERIFICACION`.
- Índices únicos parciales: `uq_suscripcion_payment_intent_id`, `uq_suscripcion_referencia_pago`.

### 6.4 Roles

- `rol` no tiene el UNIQUE inline de V1; V11 lo eliminó y agregó `uq_rol_empresa_nombre`.
- `V23` reemplazó por índices parciales:
  - `uq_rol_empresa_nombre_custom` (`WHERE id_empresa IS NOT NULL`).
  - `uq_rol_sistema_nombre` (`WHERE id_empresa IS NULL`).
- Los roles personalizados por empresa funcionan; los roles de sistema son únicos globalmente.

### 6.5 Empresa y usuario

- `empresa`: unique `codigo_empresa`, `dominio_slug`, `uq_empresa_nit` parcial.
- `usuario`: `uq_usuario_email_global` sobre `lower(email)`, unique parcial de SUPER_ADMIN y de tenant, CHECK de `tipo_usuario` (`SUPER_ADMIN`, `TENANT_ADMIN`, `TENANT_USER`).

### 6.6 Planes reales en BD

| ID | Nombre | Precio mensual | `max_usuarios` | `max_almacenes` | `max_articulos` |
|---:|---|---:|---:|---:|---:|
| 1 | BASICO | 9.00 | 3 | 2 | 200 |
| 2 | INTERMEDIO | 19.00 | 8 | 5 | 1000 |
| 3 | AVANZADO | 35.00 | 20 | 10 | 5000 |
| 4 | GRATIS | 0.00 | 1 | 1 | 50 |

Precios anuales: BASICO 86.40; INTERMEDIO 182.40; AVANZADO 336.00; GRATIS 0.00.

---

## 7. API y seguridad

### 7.1 Endpoints SaaS

| Método | Ruta | Acceso | Observación |
|---|---|---|---|
| GET | `/api/saas/planes` | Público | Lista de planes. |
| POST | `/api/saas/registro` | Público | Registro de empresa + admin + suscripción. |
| GET | `/api/saas/mi-suscripcion` | ADMIN/SUPER_ADMIN | Estado, fechas y consumos. |
| POST | `/api/saas/pagos/crear-intent` | Público | Sin rate limit; mock peligroso. |
| GET | `/api/saas/pagos/info-qr` | Público | Datos bancarios y glosa. |
| POST | `/api/saas/upgrade` | ADMIN/SUPER_ADMIN | Cambia plan; bug QR. |
| GET | `/api/saas/superadmin/tenants` | SUPER_ADMIN | Lista tenants. |
| PATCH | `/api/saas/superadmin/tenants/{id}/estado` | SUPER_ADMIN | Aprobación/suspensión genérica. |

`SaasController.java:41-91` contiene estos endpoints. `SecurityConfig.java:47-57` declara los públicos y `/api/users/**` para ADMIN/SUPER_ADMIN.

### 7.2 Multi-tenant y usuarios

- `TenantInterceptor` resuelve `empresaId` del JWT o, solo para SUPER_ADMIN, de `X-Tenant-Id`.
- Un usuario normal que envía `X-Tenant-Id` no puede suplantar; el test `MultiTenantIsolationIntegrationTest:498-509` lo cubre.
- `UsuarioService.findAll(empresaId)` (`:42-59`) ignora el filtro para no-SUPER_ADMIN y usa el tenant del contexto. `getUsuarioWithRolesOrThrow` (`:291-302`) también filtra por empresa para no-SUPER_ADMIN. **No se encontró fuga cross-tenant en listado/consulta.**
- `assignRolesByIds` (`:255-289`) bloquea asignar `SUPER_ADMIN` a un no-SUPER_ADMIN y bloquea roles de otra empresa.
- `RolController` permite listar roles a ADMIN/SUPER_ADMIN, pero `/permisos`, crear y editar solo a ADMINISTRADOR. Un SUPER_ADMIN no puede listar permisos; es una inconsistencia menor si la consola necesitara administrar roles.

### 7.3 Secretos y configuración

- No se encontraron claves `sk_live_`/`sk_test_` reales versionadas.
- Hay una clave publicable `pk_test_51UU...` en `frontend/src/environments/environment.development.ts:6` (archivo no versionado).
- `environment.ts:5` usa `pk_test_placeholder`.
- `.env` está ignorado.
- `application.yml:42` exige `JWT_SECRET` de al menos 32 caracteres; el backend no arranca sin él.

---

## 8. Frontend

### 8.1 Errores de compilación

- `tenants-dashboard.ts:154`: `</div>` extra dentro de la tabla.
- Cascada: `</td>` 155, `</tr>` 156, `</tbody>` 158, `</table>` 159, `</div>` 160, bloque 161.
- `tenants-dashboard.ts:128`: `aprobarComprobante(tenant)` no existe.
- `NG8113`: imports sin usar.
- `npm test` y `npm run build`: EXIT=1.

### 8.2 Consola de tenants

- `:123`: muestra “Aprobar comprobante” si `estadoSuscripcion === 'PENDIENTE_VERIFICACION'`.
- `abrirCambioEstado` (`:259-265`): solo considera reactivación para `SUSPENDIDA`/`CANCELADA`; para `VENCIDA` ofrece “Suspender”.
- `confirmarCambioEstado` (`:277-308`): PATCH genérico y recarga.
- `auditar` (`:310-313`): selecciona tenant y navega a `/dashboard`; no hay banner de impersonación ni registro de auditoría.
- `claseEstado` (`:315+`): colores para estados; no corrige la lógica.

### 8.3 Registro público

- `registro-empresa.ts:863`: plan GRATIS “hasta 2 usuarios”, pero el backend tiene `maxUsuarios=1`.
- `enviar` (`:1133-1224`):
  - GRATIS envía `metodoPago=GRATIS_PERMANENTE`, `comprobantePago=GRATIS`, `referenciaPago=GRATIS`.
  - Pago llama a `PagoSaasComponent.confirmar()` y envía los datos.
  - Tras 201 guarda sesión y navega a `/dashboard` sin comprobar si la suscripción quedó `PENDIENTE_VERIFICACION`.
- `pago-saas.ts:35`: regex de comprobante permite minúsculas (`/^[A-Za-z0-9][A-Za-z0-9-]{5,59}$/`).

### 8.4 Landing y fallback

`landing.ts` es un archivo nuevo/no versionado. Su fallback declara:

| Plan fallback | ID fallback | Usuarios | Artículos | Almacenes | ID real | Límites reales |
|---|---:|---:|---:|---:|---:|---|
| GRATIS | 1 | 2 | 50 | 1 | 4 | 1 usuario, 50 artículos, 1 almacén |
| BASICO | 2 | 5 | 300 | 2 | 1 | 3 usuarios, 200 artículos, 2 almacenes |
| INTERMEDIO | 3 | 15 | 1500 | 5 | 2 | 8 usuarios, 1000 artículos, 5 almacenes |
| AVANZADO | 4 | 50 | 10000 | 20 | 3 | 20 usuarios, 5000 artículos, 10 almacenes |

`seleccionarPlan` (`:823-830`) envía el ID del fallback a `/registro-empresa` como `planId`/`plan`. Si la API de planes falla y luego se recupera, el registro preselecciona el plan equivocado: “GRATIS” enviaría el ID 1 (BASICO, pago) y “AVANZADO” enviaría el ID 4 (GRATIS).

### 8.5 Suscripción y upgrade

- `suscripcion.ts` agrega “Mejorar plan” y `UpgradePlanDialog`.
- `upgrade-plan-dialog.ts`:
  - Carga planes y ofrece solo niveles superiores (`nivelPlan` compara nombres `GRATIS`/`BASICO`/`INTERMEDIO`/`AVANZADO`; los nombres reales están en mayúsculas, así que funciona).
  - `confirmarPago` llama a `PagoSaasComponent.confirmar()` y luego a `actualizarPlan`.
  - En éxito muestra “Plan actualizado” y cierra (`:266-274`), incluso si el backend devolvió `PENDIENTE_VERIFICACION`.
  - No muestra advertencia de que el plan ya cambió antes de aprobar.
  - Si el pago se completa y falla `actualizarPlan`, no hay reintento ni idempotencia; el usuario podría pagar dos veces.

### 8.6 Interceptor HTTP

- 401: logout y `/login`.
- 402: toast “Suscripción inactiva” y redirección a `/administracion/suscripcion` (`auth.interceptor.ts:47-57`); no distingue `SUSCRIPCION_PENDIENTE_VERIFICACION`.
- 403 con `codigo=LIMITE_PLAN_EXCEDIDO`: toast específico.
- Añade `X-Tenant-Id` solo para SUPER_ADMIN y excepto en `/api/saas/superadmin/` (`:30-34`).

---

## 9. Pruebas

### 9.1 Resultado actual

`./mvnw -B -ntp clean test`:

- 141 tests.
- `SaasIntegrationTest`: 27 tests, 13 failures, 0 errors.
- Resto de suites en verde: AuthFlow 15, ExpiredToken 1, TenantUniqueness 2, Proveedor 22, MultiTenantIsolation 14, TenantAsyncPropagation 1, Mps 22, Mrp 3, MrpPoliticaLote 4, NexoMrpBackendApplication 1, Notificacion 2, Report 6.
- Todos los fallos de `SaasIntegrationTest` son por `VARCHAR(20)`.

### 9.2 Proyección al corregir la longitud

De los 13 fallos actuales, 4 pasarían y 9 seguirían fallando por expectativas de `ACTIVA`/MRP 200:

| Test | Línea | Espera hoy | Tras corregir longitud |
|---|---:|---|---|
| `registroFeliz_...` | 179 | `ACTIVA` | Falla: recibe `PENDIENTE_VERIFICACION` |
| `registroPlanesDePago_periodicidadYMonto` (6 casos) | 713 | `ACTIVA` | Fallan 6 |
| `miSuscripcion_...` | 530 | `ACTIVA` | Falla |
| `empresaNueva_con0Articulos_mrpEjecutable` | 492 | MRP 200 | Falla: MRP 402 |
| `limiteExcedido_...` | 337 | 403 límite | Pasa: GRATIS ignora pago |
| `suscripcionVencida_...` | 367-404 | 402 | Pasa: fuerza `VENCIDA` |
| `registroQr_...` | 838-845 | `PENDIENTE_VERIFICACION` | Pasa |
| `upgradePlan_...` (TARJETA) | 660 | `ACTIVA` | Pasa |
| `registro_nitDuplicado`/`registro_emailDuplicado` | 237/284 | 409 | Pasan |
| `registroGratis_...` | 541 | GRATIS permanente | Pasa |

> La proyección es estática, basada en el código y las aserciones; no se ejecutó porque el fix no se aplicó al proyecto.

### 9.3 Pruebas debilitadas

- `AuthFlowIntegrationTest`: editar un rol de sistema ahora espera `404` (`:331`). Ya no comprueba que los permisos no se hayan alterado. `GET /api/roles/permisos` sigue esperando 3 permisos (`:264`).
- `MultiTenantIsolationIntegrationTest`: el rol de prueba pasó de `OPERADOR_TOTAL` a `ADMINISTRADOR` (`:190`), perdiendo cobertura de rol personalizado. A cambio agrega:
  - `GET /api/roles` oculta SUPER_ADMIN a admin de empresa (`:409-418`).
  - `GET /api/roles` incluye SUPER_ADMIN para SUPER_ADMIN (`:421-428`).
  - SUPER_ADMIN lista usuarios con `X-Tenant-Id` (`:432-440`).
- `RolCrossTenantTest` cubre 404 de rol sistema, aislamiento, asignación cruzada y nombres reservados 409; no cubre explícitamente que SUPER_ADMIN se oculte (eso quedó en MultiTenant).

### 9.4 Cobertura faltante

- Comprobante exacto duplicado y variante de caso (unit + integración).
- Dos registros GRATIS consecutivos.
- QR/TRANSFERENCIA → 402 en rutas de negocio.
- Aprobación/rechazo SUPER_ADMIN automatizado, con auditoría.
- Transición de estado inválida y reactivación de `VENCIDA`.
- Upgrade QR: el plan no debe cambiar hasta aprobar.
- Pago pago con `fechaFin=NULL`.
- Rate limiting de `crear-intent`/`info-qr`.
- Migración `V25` con datos preexistentes que colisionan por caso.
- `SIN_SUSCRIPCION` y `CANCELADA` por HTTP.
- Múltiples suscripciones por empresa.
- UI de roles tras el 404 de rol sistema.
- Fallback de `landing.ts` con API caída.

### 9.5 Frontend

`npm test` y `npm run build` no se pudieron completar por los errores de compilación de H-03. No hay resultados de pruebas runtime.

---

## 10. Despliegue y configuración

### 10.1 Docker Compose

- `compose.yaml:24`: perfil `postgres`.
- `:29-32`: `STRIPE_SECRET_KEY=sk_test_mock`, `STRIPE_PUBLIC_KEY=pk_test_mock`, `STRIPE_CURRENCY=USD`, `STRIPE_MOCK_ENABLED=true` por defecto.
- No define `SUPER_ADMIN_EMAIL/PASSWORD` ni `NEXO_ADMIN_PASSWORD`.
- Es adecuado para desarrollo local, pero peligroso si se expone públicamente con mock.

### 10.2 Workflow GCP

- `deploy-gcp.yml:179`: `SPRING_PROFILES_ACTIVE=postgres`, `DB_URL`, `DB_USERNAME`, `NEXO_ADMIN_EMAIL=admin@nexomrp.local`, `CORS_ALLOWED_ORIGINS`.
- `:180`: secrets `DB_PASSWORD`, `JWT_SECRET`, `NEXO_ADMIN_PASSWORD`.
- Falta `STRIPE_*` y `SUPER_ADMIN_*`.
- Con los defaults, `StripePaymentService` lanza excepción en el constructor; el servicio no levanta.
- Sin `SUPER_ADMIN_PASSWORD`, `RolBaseInitializer` no crea el SUPER_ADMIN.
- `--max 1` mitiga parcialmente el mapa en memoria de Stripe mock, pero no el resto.

### 10.3 `.env.example`

- `STRIPE_MOCK_ENABLED=false` con claves placeholder (`sk_test_TU_CLAVE...`).
- Si se copia sin reemplazar, el backend arranca (las claves no son exactamente `sk_test_mock`/`pk_test_mock`), pero los pagos reales fallarán.
- No incluye `SUPER_ADMIN_*`.

---

## 11. No verificado

- Frontend runtime y build de producción: bloqueados por H-03.
- Deploy real a Cloud Run: no ejecutado; H-02 es inferencia determinista de código/config.
- Stripe Sandbox real: no probado; solo mock.
- Flujo QR real sobre el esquema sin alterar: no completable; se simuló en BD desechable.
- Rechazo de comprobante y transición inválida: no existe endpoint; no probado.
- Concurrencia, doble submit y múltiples instancias: no probado.
- `V25` aplicada por Flyway sobre una copia con variantes de caso: no probado; se validó con SQL manual.
- `SIN_SUSCRIPCION` y `CANCELADA` por HTTP: solo código.
- UI de roles después del 404 de rol sistema: no probada en navegador.
- Fallback de `landing.ts`: no ejercitado en navegador; confirmado por código/DB.
- Rate limiting: no existe; no probado.
- `caja_negra_log`: tabla sin escrituras; no hay API de auditoría.
- `UsuarioService.findAll(empresaId)`: revisado y sin fuga cross-tenant; no se añadió test específico.
- Múltiples suscripciones por empresa: no probado; H-17 latente.

---

## 12. Plan de corrección con tests de aceptación

| # | Corrección | Test de aceptación |
|---|---|---|
| 1 | Ampliar `estado` a `VARCHAR(30)` en entidad y BD. Si `V24` ya está aplicada, crear `V26`; no editar `V24`/`V25` aplicadas. | `registroQr` 201; `mi-suscripcion` devuelve `PENDIENTE_VERIFICACION`; `/api/almacenes` 402; ningún 409 por longitud. |
| 2 | Normalizar comprobantes en servicio (`trim().toUpperCase(Locale.ROOT)`) y crear índice único sobre `UPPER(TRIM(referencia_pago))`; detectar/resolver colisiones antes de migrar. | `ABC123` y `abc123` → 409; migración con datos preexistentes falla con mensaje claro o resuelve; datos viejos normalizados. |
| 3 | Decidir el diseño QR/transferencia y alinear código, tests y README. Si se mantiene aprobación pendiente: `estado=PENDIENTE_VERIFICACION`. | `registroPlanesDePago` y `registroFeliz` esperan pending; `miSuscripcion` pending; README corregido; tests de 402 en rutas de negocio. |
| 4 | Endpoint dedicado `aprobar`/`rechazar`, transaccional, con `fechaInicio`/`fechaFin` y auditoría en `caja_negra_log`. Reactivar `VENCIDA` debe exigir nuevo período o extender fecha. | Aprobar pending → 200 acceso y fila de auditoría; rechazar → 402 y sin cambio de plan; `ACTIVA` con fecha pasada → 200 solo si se extendió; `caja_negra_log>0`. |
| 5 | Upgrade QR/TRANSFERENCIA: guardar la solicitud pendiente sin tocar plan/fechas actuales; aplicar solo al aprobar; rechazo no altera nada. | Empresa free conserva plan y acceso; aprobar aplica plan/fechas; rechazar deja todo igual; no hay bloqueo durante la revisión. |
| 6 | Corregir frontend: quitar `</div>` extra, implementar `aprobarComprobante`, mensaje de pending, mensaje específico para `SUSCRIPCION_PENDIENTE_VERIFICACION`, no mostrar “Plan actualizado” si pending, ofrecer reactivación de `VENCIDA`. | `npm run build` y `npm test` en verde; botón aprobar funciona; registro QR muestra aviso; upgrade pending no miente. |
| 7 | Corregir fallback de `landing.ts`: IDs 1/2/3/4 = BASICO/INTERMEDIO/AVANZADO/GRATIS o mapear por nombre; alinear límites y texto free a 1 usuario. | Con API de planes caída, elegir GRATIS no envía plan pago; límites mostrados coinciden con DB; test unitario del fallback. |
| 8 | Deploy: setear `STRIPE_SECRET_KEY`, `STRIPE_PUBLIC_KEY`, `STRIPE_MOCK_ENABLED=false`, `SUPER_ADMIN_EMAIL/PASSWORD` como secrets; no usar mock en producción. | Cloud Run arranca, `/actuator/health` 200, login SUPER_ADMIN 200, pago TARJETA real/sandbox funciona; `crear-intent` no genera planes gratis. |
| 9 | Seguridad/robustez: rate limit en endpoints públicos, sanitizar errores SQL, TTL/límite para `mockIntents`, limpiar `estadoPago` al suspender/cancelar. | 429 al exceder límite; 409 sin SQL/tabla/columna; mapa no crece indefinidamente; `SUSPENDIDA` no conserva `APROBADO`. |
| 10 | Unificar consulta de suscripción (`fechaFin` vs `id`) y agregar tests de múltiples filas. | Aprobar/leer siempre la suscripción vigente correcta; test con históricas. |

### 12.1 Orden recomendado

1. **Desbloquear compilación y persistencia:** H-01 y H-03.
2. **Cerrar el bypass de comprobantes:** H-04.
3. **Definir la regla de negocio QR:** H-05 y actualizar tests.
4. **Implementar aprobación/rechazo real:** H-07 y H-06.
5. **Corregir frontend y UX:** H-12 a H-15.
6. **Asegurar despliegue y pagos:** H-02 y H-08.
7. **Endurecer seguridad:** H-09, H-16, H-19.
8. **Limpiar deuda menor:** H-17 y H-18.

---

## 13. Anexos de evidencia

### 13.1 Comandos ejecutados

```bash
# Backend
cd backend
./mvnw -B -ntp clean test

# Frontend
cd frontend
npm test
npm run build

# Estado del repositorio
git status --porcelain

# PostgreSQL de auditoría
docker exec nexo-audit-pg-readonly psql -U nexomrp -d nexomrp -c "\d suscripcion_empresa"
docker exec nexo-audit-pg-readonly psql -U nexomrp -d nexomrp -t -A -c "SELECT ... FROM plan_suscripcion ORDER BY id_plan;"
docker exec nexo-audit-pg-readonly psql -U nexomrp -d nexomrp -t -A -c "SELECT count(*) FROM caja_negra_log;"

# HTTP de auditoría
curl -s -X POST http://localhost:18080/api/auth/login ...
curl -s http://localhost:18080/api/almacenes -H "Authorization: Bearer ..."
curl -s -X PATCH http://localhost:18080/api/saas/superadmin/tenants/6/estado ...
curl -s -X POST http://localhost:18080/api/saas/upgrade ...
```

### 13.2 Salidas HTTP/SQL clave

| Escenario | Resultado |
|---|---|
| Registro QR `ABC123` | 201 |
| Registro QR `abc123` en otra empresa | 201 |
| Registro QR `ABC123` repetido | 409 `Este comprobante ya fue utilizado en otra suscripción.` |
| Suscripción pending (`AUDIT-QR-PEND-1`) | `estado=PENDIENTE_VERIFICACION`, plan INTERMEDIO, `fechaFin=2026-11-25` |
| `/api/almacenes` con pending | 402 `SUSCRIPCION_PENDIENTE_VERIFICACION` |
| PATCH empresa 6 a `ACTIVA` | 204; DB `ACTIVA`/`APROBADO`; `/api/almacenes` 200 |
| Upgrade QR empresa 7 | 200; plan 2; `fechaInicio=2026-10-25`; `fechaFin=2026-11-25`; `/api/almacenes` 402 |
| Empresa 7 `VENCIDA` con `fechaFin=2025-01-01` | `/api/almacenes` 402 |
| PATCH empresa 7 a `ACTIVA` | 204; DB `ACTIVA`/`APROBADO`; `fechaFin=2025-01-01`; `/api/almacenes` 402 |
| Plan pago `ACTIVA` con `fechaFin=NULL` | `/api/almacenes` 200 |
| Plan GRATIS `ACTIVA` con `fechaFin=2025-01-01` | `/api/almacenes` 200 |
| Tenant admin `GET /api/saas/superadmin/tenants` | 403 |
| SUPER_ADMIN `GET /api/saas/superadmin/tenants` | 200 |
| `caja_negra_log` tras aprobación | `count=0` |

### 13.3 Pruebas: salida resumida

```text
SaasIntegrationTest: Tests run: 27, Failures: 13, Errors: 0
AuthFlowIntegrationTest: 15 OK
MultiTenantIsolationIntegrationTest: 14 OK
ProveedorIntegrationTest: 22 OK
MpsIntegrationTest: 22 OK
MrpIntegrationTest: 3 OK
MrpPoliticaLoteIntegrationTest: 4 OK
NotificacionIntegrationTest: 2 OK
ReportIntegrationTest: 6 OK
```

### 13.4 Frontend: errores

```text
NG5002: Unexpected closing tag "div". ...
NG5002: Unexpected closing tag "td". ...
NG5002: Unexpected closing tag "tr". ...
NG5002: Unexpected closing tag "tbody". ...
NG5002: Unexpected closing tag "table". ...
NG5002: Unexpected closing block. ...
NG8113: All imports are unused
```

### 13.5 Archivos relevantes

**Backend**

- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasService.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/controller/SaasController.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/SuscripcionEmpresa.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/dto/SaasDtos.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/repository/SuscripcionEmpresaRepository.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/security/SuscripcionInterceptor.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/StripePaymentService.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/config/tenant/WebMvcTenantConfig.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/config/tenant/TenantInterceptor.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/config/SecurityConfig.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/common/ApiExceptionHandler.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/security/UsuarioService.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/security/UsuarioController.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/security/RolBaseInitializer.java`
- `backend/src/main/java/bo/edu/uagrm/nexomrp/security/RolBaseService.java`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/application-local.yml`
- `backend/src/main/resources/db/migration/V20__sprint2_5_planes_precios_periodicidad.sql`
- `backend/src/main/resources/db/migration/V21__stripe_payment_intent_suscripcion.sql`
- `backend/src/main/resources/db/migration/V22__suscripcion_referencia_pago.sql`
- `backend/src/main/resources/db/migration/V23__rol_tenant_partial_indexes.sql`
- `backend/src/main/resources/db/migration/V24__suscripcion_estados_check.sql`
- `backend/src/main/resources/db/migration/V25__suscripcion_comprobante_unico.sql`
- `backend/src/test/java/bo/edu/uagrm/nexomrp/saas/SaasIntegrationTest.java`
- `backend/src/test/java/bo/edu/uagrm/nexomrp/auth/AuthFlowIntegrationTest.java`
- `backend/src/test/java/bo/edu/uagrm/nexomrp/config/tenant/MultiTenantIsolationIntegrationTest.java`
- `backend/src/test/java/bo/edu/uagrm/nexomrp/security/RolCrossTenantTest.java`

**Frontend**

- `frontend/src/app/features/saas/admin/tenants-dashboard/tenants-dashboard.ts`
- `frontend/src/app/features/saas/admin/suscripcion/suscripcion.ts`
- `frontend/src/app/features/saas/admin/suscripcion/upgrade-plan-dialog.ts`
- `frontend/src/app/features/saas/public/registro-empresa.ts`
- `frontend/src/app/features/saas/public/landing.ts`
- `frontend/src/app/features/saas/public/planes.ts`
- `frontend/src/app/features/saas/shared/pago-saas.ts`
- `frontend/src/app/features/saas/data/saas.models.ts`
- `frontend/src/app/features/saas/data/saas-api.service.ts`
- `frontend/src/app/core/interceptors/auth.interceptor.ts`
- `frontend/src/app/core/guards/super-admin.guard.ts`
- `frontend/src/app/core/permissions/role.model.ts`
- `frontend/src/app/app.routes.ts`
- `frontend/src/app/features/administracion/usuarios/components/permisos-modal.ts`
- `frontend/src/app/features/administracion/usuarios/pages/roles-permisos.ts`

**Configuración**

- `.github/workflows/deploy-gcp.yml`
- `compose.yaml`
- `.env.example`
- `README.md`
- `front.md`

---

## 14. Limpieza pendiente de la auditoría

- Backend de auditoría en `http://localhost:18080` (log `backend-postgres.log` muestra PID 13928; `jps` también lista 22192).
- Contenedor PostgreSQL de auditoría `nexo-audit-pg-readonly`.
- Archivos temporales en `C:/Users/LENOVO/AppData/Local/Temp/opencode/`: `backend-test.log`, `backend-test-isolated.log`, `frontend-test.log`, `frontend-build.log`, `backend-postgres.log`, `registro-qr-pg.json`, `registro-free-pg.json`, `qr-pending.out`, `super-login.out`, `free-upg.out`, `upg.out`, `resp.json`.

**No olvidar:** la BD de auditoría fue alterada (`estado VARCHAR(30)` y datos de prueba). No reutilizarla como evidencia de un fix; el proyecto sigue con `VARCHAR(20)`.
