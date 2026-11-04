# Bitácora Técnica de Implementación: SaaS Multi-Tenant, Onboarding Fabril y Control de Módulos (NexoMRP)

**Documento:** `livi.md`  
**Proyecto:** NexoMRP - Sistema de Planificación de Requerimientos de Materiales y Producción  
**Rama de Trabajo:** `ev-H`  
**Fecha:** 27 de Octubre de 2026  
**Autor:** Antigravity (Pair Programming con Livi)  
**Referencia Base:** `informe_multi_tenant_ev_h.md`  

---

## 1. Resumen Ejecutivo y Diagnóstico Previo

Antes de esta intervención, la rama `ev-H` contaba con una base funcional del Sprint 2 y entidades multi-tenant básicas, pero presentaba fallas estructurales críticas identificadas en la auditoría técnica:

1. **Flujo de Registro Desconectado e Incompleto:**
   - `/planes` enviaba parámetros (`planId`, `periodo`), pero `/registro-empresa` los ignoraba.
   - La pantalla de registro forzaba valores hardcodeados (`nit: '0'`, `razonSocial: 'Taller de...'`, `planId: 4`, `metodoPago: 'TRIAL_14_DIAS'`).
   - No existía soporte para capturar pagos reales (Stripe o QR bancario) durante el alta pública.
2. **Ausencia de Parametrización Fabril (Onboarding):**
   - Un sistema MRP industrial requiere conocer de antemano el sector, la jornada laboral (5 ó 6 días), los turnos diarios, el horizonte de cálculo MRP y el tipo de manufactura (MTS/MTO). Esta información no se capturaba ni se persistía.
3. **Fuga de Funcionalidad (Sin Gating Cualitativo de Módulos):**
   - No existía tabla ni seguridad para restringir qué módulos incluye cada plan.
   - Cualquier empresa registrada en Plan `GRATIS` ($0) tenía acceso irrestricto al Motor MRP, MPS, Demanda, Reportes y Proveedores, debido a que el rol `ADMINISTRADOR` recibía indiscriminadamente todos los permisos del sistema en el token JWT y en el menú lateral.
4. **Inestabilidad de Pruebas y Compilación:**
   - Fallaban 6 pruebas en `SaasIntegrationTest` por discrepancias entre el modelo de Plan Gratis permanente y el Trial de 14 días.
   - El `pom.xml` exigía `<java.version>25</java.version>`, impidiendo la compilación en entornos con JDK 21 LTS.

---

## 2. Matriz de Módulos por Plan de Suscripción

Planes vigentes desde `V45__planes_editables_y_ajustes_plataforma.sql` (en los perfiles `local` y `test` los siembra
`SaasDataInitializer` con los mismos valores). Cada plan incluye todo lo del anterior, y el Super Admin puede cambiarlos desde
**Planes** ([consola-super-admin.md](consola-super-admin.md)). El plan Gratis es permanente y lo limita el volumen; lo de "prueba
de 14 días" que aparece más abajo en esta bitácora es historia.

| Módulo del Sistema | GRATIS (no vence) | BÁSICO | INTERMEDIO | AVANZADO |
|---|:---:|:---:|:---:|:---:|
| **Catálogo de Artículos** (`CATALOGO`) | ✅ | ✅ | ✅ | ✅ |
| **Producción Básica y Estructuras BOM** (`PRODUCCION_BASICA`) | ✅ | ✅ | ✅ | ✅ |
| **Gestión de Inventarios y Almacenes** (`INVENTARIOS`) | ✅ | ✅ | ✅ | ✅ |
| **Notificaciones y Alertas** (`NOTIFICACIONES`) | ✅ | ✅ | ✅ | ✅ |
| **Respaldos** (`RESPALDOS`) | Manuales | Manuales y automáticos | Manuales y automáticos | Manuales y automáticos |
| **Demanda y Pedidos de Clientes** (`DEMANDA_PEDIDOS`) | ✅ | ✅ | ✅ | ✅ |
| **Plan Maestro de Producción y ATP** (`MPS`) | ✅ | ✅ | ✅ | ✅ |
| **Motor de Planificación MRP** (`MOTOR_MRP`) | ✅ | ✅ | ✅ | ✅ |
| **Gestión de Proveedores** (`PROVEEDORES`) | ❌ | ✅ | ✅ | ✅ |
| **Reportes, QBE y tablero BI** (`REPORTES`) | ❌ | ❌ | ✅ | ✅ |
| **Reportes por Voz / Lenguaje Natural** (`REPORTES_IA`) | ❌ | ❌ | ❌ | ✅ |
| **Usuarios** | 3 | 15 | 40 | Ilimitados |
| **Artículos / Productos** | 100 | 2.000 | 10.000 | Ilimitados |
| **Almacenes Físicos** | 2 | 5 | 15 | 50 |
| **Precio mensual (USD)** | 0 | 19 | 49 | 99 |
| **Precio anual (USD, 20 % menos)** | — | 182,40 | 470,40 | 950,40 |

Todos los planes incluyen roles y permisos por módulo, bitácora de auditoría, personalización y la app
móvil. `GET /api/saas/planes` devuelve en `caracteristicas` la lista de beneficios que muestran la
página pública, el registro y el diálogo de cambio de plan: primero la capacidad (usuarios, almacenes
y artículos) y luego los módulos.

---

## 3. Arquitectura y Fases Implementadas

```mermaid
flowchart TD
    subgraph Publico[Web Pública]
        P[Página /planes] -->|planId + periodo| R[Wizard /registro-empresa]
        R -->|Paso 1| R1[Empresa y Admin]
        R1 -->|Paso 2| R2[Onboarding Fabril]
        R2 -->|Paso 3| R3[Checkout Stripe / QR / Trial]
    end

    subgraph Backend[Backend Spring Boot]
        R3 -->|POST /api/saas/registro| Svc[SaasService]
        Svc --> V31[(V31: plan_modulo)]
        Svc --> V32[(V32: cuestionario_onboarding)]
        Svc --> Seeder[SaasEmpresaSeeder]
        Seeder --> Cal[CalendarioFabrica: 5 o 6 dias]
        Seeder --> Param[ParametroSistema: Horizonte Semanas]
        Svc --> JWT[JwtTokenService: claim modulos + permisos filtrados]
    end

    subgraph Seguridad[Seguridad y Gating]
        JWT --> PMI[PlanModuleInterceptor: 403 Forbidden si no contratado]
        JWT --> PMG[planModuleGuard Angular Router]
        JWT --> Side[Sidebar Menu reactivo]
    end

    subgraph Admin[Panel del Tenant]
        PMG --> Dash[/dashboard]
        Side --> Users[/users: Widget de Cuotas y Limite]
        Side --> Sub[/administracion/suscripcion: Perfil Fabril y Modulos]
    end
```

---

### Fase 1: Base de Datos y Migraciones Flyway

1. **Ajuste de `backend/pom.xml`:**
   - Se configuró `<java.version>21</java.version>` garantizando compatibilidad cruzada tanto en entornos JDK 21 como JDK 25.
2. **Migración `V31__plan_modulos_gating.sql`:**
   - Creación de la tabla relacional `plan_modulo (id_plan, modulo)` con llaves foráneas en cascada e índices.
   - Sembrado de módulos habilitados para los planes `GRATIS`, `BASICO`, `INTERMEDIO` y `AVANZADO`.
3. **Migración `V32__cuestionario_onboarding.sql`:**
   - Creación de la tabla `cuestionario_onboarding`:
     - `id_empresa` (BIGINT UNIQUE con FK hacia `empresa`).
     - `rubro` (VARCHAR).
     - `dias_laborales` (INT, 5 ó 6).
     - `turnos_trabajo` (INT, 1, 2 ó 3).
     - `horizonte_semanas` (INT, 4, 8, 12 ó 24).
     - `tipo_manufactura` (VARCHAR, ej. `MTS`, `MTO`, `POR_LOTES`).
     - `tamano_personal` (VARCHAR).

---

### Fase 2: Backend Core (Servicios, DTOs y Seguridad)

1. **Entidades JPA:**
   - [`PlanSuscripcion.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/PlanSuscripcion.java): Mapeo `@ElementCollection` de `modulos` con gestión defensiva mutable (`modulos.clear()`, `addAll()`) evitando excepciones de inmutabilidad en Hibernate 7.
   - [`CuestionarioOnboarding.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/CuestionarioOnboarding.java) y [`CuestionarioOnboardingRepository.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/repository/CuestionarioOnboardingRepository.java): Mapeo completo de la tabla `cuestionario_onboarding`.
2. **Semillado Fabril Inteligente:**
   - [`SaasEmpresaSeeder.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasEmpresaSeeder.java): Se sobrecargó `seedEmpresaNueva(empresaId, diasLaborales, horizonteSemanas)` para:
     - Configurar los sábados como laborables en `CalendarioFabrica` si el cliente especificó 6 días laborales; caso contrario, lunes a viernes.
     - Parametrizar `ParametroSistema.horizonteSemanas` según la selección del onboarding (ej. 8, 12 ó 24 semanas).
3. **Interceptor de Seguridad Backend (Gating):**
   - [`PlanModuleInterceptor.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/security/PlanModuleInterceptor.java):
     - Intercepta solicitudes hacia `/api/mrp/**`, `/api/mps/**`, `/api/pedidos-clientes/**`, `/api/proveedores/**` y `/api/reportes/**`.
     - Si la empresa no tiene el módulo contratado, responde de inmediato con `HTTP 403 Forbidden`:
       ```json
       {
         "type": "about:blank",
         "title": "Módulo no contratado",
         "status": 403,
         "detail": "El plan actual de su empresa (GRATIS) no incluye el módulo 'MOTOR_MRP'. Actualice su suscripción para acceder a esta funcionalidad.",
         "codigo": "MODULO_NO_CONTRATADO",
         "moduloRequerido": "MOTOR_MRP"
       }
       ```
   - Registrado en [`WebMvcTenantConfig.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/config/tenant/WebMvcTenantConfig.java).
4. **JWT Seguro con Claim de Módulos:**
   - [`JwtTokenService.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/auth/JwtTokenService.java):
     - Inyecta el claim `"modulos"` en el token.
     - Filtra los permisos de los administradores del tenant para que solo contengan permisos pertenecientes a los módulos de su plan contratado. Mantiene siempre garantizados `SEGURIDAD` y `PARAMETROS_SISTEMA` a través de la presencia universal de `CATALOGO`.
5. **Endpoints en [`SaasController.java`](../../../backend/src/main/java/bo/edu/uagrm/nexomrp/saas/controller/SaasController.java):**
   - `GET /api/saas/mis-modulos`: Retorna la lista de módulos habilitados del tenant autenticado.
   - `GET /api/saas/mi-onboarding`: Retorna el cuestionario fabril registrado por la empresa.

---

### Fase 3: Frontend - Wizard de Registro en 3 Pasos y Checkout

1. **Reconstrucción Integral de [`registro-empresa.ts`](../../../frontend/src/app/features/saas/public/registro-empresa.ts):**
   - **Paso 1 (Empresa & Admin):** Razón Social, NIT real, Nombre, Apellido, Email y Contraseña.
   - **Paso 2 (Perfil Fabril):** Rubro industrial (iconos temáticos), tipo de manufactura (MTS / MTO / Híbrido), jornada laboral semanal (5 ó 6 días), turnos de trabajo (1, 2 ó 3) y horizonte de planificación MRP.
   - **Paso 3 (Plan y Checkout):**
     - Selector interactivo de periodicidad Mensual / Anual (-20% de ahorro).
     - Reconoce automáticamente el plan transferido desde `/planes`.
     - Si es **Plan GRATIS**: Mensaje claro de Trial de 14 días ($0) sin solicitar tarjeta ni comprobante.
     - Si es **Plan de Pago**: Incrusta [`pago-saas.ts`](../../../frontend/src/app/features/saas/shared/pago-saas.ts) con soporte para Tarjeta Stripe y QR bancario dinámico (glosa `NEXO-{NIT}-{PLAN}`).
   - Al completar el alta, inicia sesión de forma transparente con `auth.setSession(res)` y redirige a `/dashboard`.
2. **Corrección en [`pago-saas.ts`](../../../frontend/src/app/features/saas/shared/pago-saas.ts):**
   - Flexibilización de la validación del comprobante QR para aceptar tanto el código/transacción escrito manualmente como la captura de pantalla adjunta.

---

### Fase 4: Frontend - Gating Visual, Sidebar y Router Guards

1. **Servicio de Autenticación ([`auth.service.ts`](../../../frontend/src/app/core/auth/auth.service.ts)):**
   - Señal reactiva `userModules` extraída del token JWT.
   - Método helper `hasModule(moduleName: string): boolean`.
2. **Menú Lateral Adaptativo ([`sidebar-menu.config.ts`](../../../frontend/src/app/layout/sidebar/sidebar-menu.config.ts)):**
   - Atributo `requiredModule` asignado a cada ítem del menú:
     - Catálogo / Artículos / BOM $\rightarrow$ `CATALOGO` / `PRODUCCION_BASICA`
     - Almacenes / Stock / Movimientos $\rightarrow$ `INVENTARIOS`
     - Pedidos Clientes $\rightarrow$ `DEMANDA_PEDIDOS`
     - MPS y ATP $\rightarrow$ `MPS`
     - Ejecución MRP, Políticas de Lote y Pegging $\rightarrow$ `MOTOR_MRP`
     - Proveedores $\rightarrow$ `PROVEEDORES`
     - Reportes $\rightarrow$ `REPORTES`
     - Notificaciones $\rightarrow$ `NOTIFICACIONES`
   - Ocultamiento automático de grupos o ítems cuando la empresa no cuenta con el módulo en su plan.
3. **Guard Funcional de Rutas ([`plan-module.guard.ts`](../../../frontend/src/app/core/guards/plan-module.guard.ts)):**
   - Valida el acceso por URL a `/mrp/**`, `/produccion/mps/**`, `/produccion/pedidos-clientes/**`, `/compras/proveedores/**` y `/reportes/**`. Si el tenant no tiene contratado el módulo, bloquea la navegación y redirige.
4. **Cambio de plan con la sesión abierta:**
   - Los módulos y permisos viajan en el token, así que tras un cambio de plan hay que renovarlo:
     `POST /api/auth/refresh` emite un token con los módulos y permisos vigentes (el anterior sigue
     válido hasta vencer, para no cortar peticiones en curso).
   - `AuthService.syncPlanModules()` compara `GET /api/saas/mis-modulos` con los módulos del token y
     renueva la sesión si cambiaron. Se llama al confirmar un pago con tarjeta y, para los pagos por QR
     que el Super Admin aprueba después, al entrar a la aplicación y cada vez que el usuario vuelve a la
     pestaña (como mucho una vez por minuto). El menú se actualiza sin cerrar sesión.

---

### Fase 5: Frontend - Gestión de Cuotas y Perfil Fabril en Suscripción

1. **Aislamiento Arquitectónico y Modelo Compartido:**
   - Creación de [`suscripcion-resumen.model.ts`](../../../frontend/src/app/shared/models/suscripcion-resumen.model.ts) en `@shared/models/` para evitar violaciones de la regla ESLint `import-x/no-restricted-paths` entre dominios (`features/saas` hacia `features/administracion`).
   - Inclusión del método `getSuscripcion()` en [`usuarios.service.ts`](../../../frontend/src/app/features/administracion/usuarios/services/usuarios.service.ts).
2. **Control de Cuotas de Licencias en [`/users`](../../../frontend/src/app/features/administracion/usuarios/pages/users.html):**
   - Banner superior con la cuota de usuarios del plan: cuentas utilizadas vs límite permitido y porcentaje de capacidad con barra dinámica.
   - Botón *"Nuevo usuario"* deshabilitado automáticamente con tooltip si se alcanza la cuota máxima (`max_usuarios`).
   - Alerta con `MessageService` bloqueando la apertura del formulario si el límite fue alcanzado.
3. **Visualización en [`/administracion/suscripcion`](../../../frontend/src/app/features/saas/admin/suscripcion/suscripcion.html):**
   - Tarjeta con chips detallados de **Módulos habilitados en este Plan**.
   - Tarjeta de **Perfil Fabril & Parámetros Industriales** mostrando sector industrial, manufactura, jornada de 5/6 días, turnos y horizonte MRP.
   - Diálogo de **Mejorar Plan (Upgrade)** con pasarela Stripe y QR bancario.

---

## 4. Solución al Incidente de Base de Datos Local H2

Al ejecutar `./mvnw spring-boot:run` en local se presentó el error:
```text
Caused by: org.h2.jdbc.JdbcSQLSyntaxErrorException: Columna "r1_0.es_personalizado" no encontrada
Column "r1_0.es_personalizado" not found; SQL statement:
select r1_0.id_rol,r1_0.id_empresa,r1_0.es_personalizado,r1_0.nombre from rol r1_0 where upper(r1_0.nombre)=upper(?)
```

* **Causa Raíz:** El archivo persistente local `backend/data/nexomrp.mv.db` (excluido de git) había sido generado en una ejecución previa antes de la adición de la columna `es_personalizado` en la entidad `Rol`. Con `ddl-auto: update`, H2 no pudo alterar la tabla con datos existentes.
* **Solución Aplicada:** Se respaldó y eliminó el archivo obsoleto en `backend/data/`. En el siguiente arranque, Hibernate y los initializers (`RolBaseInitializer`, `SaasDataInitializer`) crearon el esquema limpio con todas sus columnas en **12.5 segundos**.

---

## 5. Pruebas y Evidencia de Ejecución en Vivo

### Pruebas Automatizadas

| Suite de Pruebas | Comando | Resultado |
|---|---|---|
| **Backend Suite Completa** | `./mvnw -B -ntp test` | **166 de 166 tests pasados (BUILD SUCCESS)** |
| **SaaS Multi-Tenant Backend** | `SaasIntegrationTest` | **41 de 41 tests pasados** |
| **Gating de Módulos Backend** | `PlanModuleGatingIntegrationTest` | **Tests de bloqueo 403 pasados** |
| **Aislamiento Multi-Tenant** | `MultiTenantIsolationIntegrationTest` | **15 de 15 tests pasados** |
| **Frontend Suite Completa** | `npm test` | **184 de 184 tests pasados (25 suites en verde)** |
| **Compilación Frontend** | `npm run build` | **BUILD SUCCESS** (dist/frontend generado) |
| **Reglas ESLint** | `npm run lint` | **0 errores** (fronteras arquitectónicas limpias) |

### Verificación con Servidores en Vivo (Puertos 8080 y 4200)

1. **Catálogo de Planes Público:**
   ```bash
   curl -s http://localhost:8080/api/saas/planes
   ```
   *Respuesta:* Retorna los 4 planes (`GRATIS`, `BASICO`, `INTERMEDIO`, `AVANZADO`) con sus módulos asociados.

2. **Registro de Empresa Fabril con Onboarding:**
   ```bash
   curl -s -X POST http://localhost:8080/api/saas/registro \
     -H "Content-Type: application/json" \
     -d '{
       "razonSocial": "Carpinteria El Roble",
       "nit": "8765432109",
       "adminNombre": "Daniel",
       "adminApellido": "Vargas",
       "adminEmail": "daniel@elroble.com",
       "adminPassword": "Password123!",
       "planId": 1,
       "periodicidad": "MENSUAL",
       "metodoPago": "TRIAL_14_DIAS",
       "comprobantePago": "TRIAL_14_DIAS",
       "rubro": "MADERA_MUEBLES",
       "tipoManufactura": "MTO",
       "diasLaborales": 5,
       "turnosTrabajo": 1,
       "horizonteSemanas": 8
     }'
   ```
   *Resultado:* Registró la empresa, creó la suscripción Trial de 14 días y emitió el token JWT con claims `empresaId: 4` y `modulos: ["CATALOGO", "INVENTARIOS"]`.

3. **Verificación de Parámetros Semillados Automáticamente:**
   ```bash
   curl -s -H "Authorization: Bearer <TOKEN>" http://localhost:8080/api/configuracion
   ```
   *Resultado:* `200 OK` retornando `horizonteSemanas: 8` y moneda `BOB`.

4. **Verificación de Bloqueo por Módulo No Contratado:**
   ```bash
   curl -s -i -H "Authorization: Bearer <TOKEN_GRATIS>" http://localhost:8080/api/mrp/corridas
   ```
   *Resultado:* `HTTP 403 Forbidden` (`codigo: "MODULO_NO_CONTRATADO"`, `moduloRequerido: "MOTOR_MRP"`).

5. **Verificación de Límite de Licencias de Usuarios:**
   Al intentar crear un segundo usuario en la empresa con Plan Gratis (`maxUsuarios: 1`):
   ```bash
   curl -s -i -X POST http://localhost:8080/api/users ...
   ```
   *Resultado:* `HTTP 403 Forbidden` (`codigo: "LIMITE_PLAN_EXCEDIDO"`, `recurso: "usuarios"`, `limite: 1`, `actual: 1`).

---

## 6. Archivos Creados y Modificados

### Archivos Nuevos
* `backend/src/main/resources/db/migration/V31__plan_modulos_gating.sql`
* `backend/src/main/resources/db/migration/V32__cuestionario_onboarding.sql`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/CuestionarioOnboarding.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/repository/CuestionarioOnboardingRepository.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/security/PlanModuleInterceptor.java`
* `backend/src/test/java/bo/edu/uagrm/nexomrp/saas/PlanModuleGatingIntegrationTest.java`
* `frontend/src/app/core/guards/plan-module.guard.ts`
* `frontend/src/app/shared/models/suscripcion-resumen.model.ts`
* `livi.md`

### Archivos Modificados
* `backend/pom.xml`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/auth/AuthDtos.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/auth/AuthService.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/auth/JwtTokenService.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/config/tenant/WebMvcTenantConfig.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/controller/SaasController.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/dto/SaasDtos.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/model/PlanSuscripcion.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasDataInitializer.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasEmpresaSeeder.java`
* `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasService.java`
* `backend/src/test/java/bo/edu/uagrm/nexomrp/saas/SaasIntegrationTest.java`
* `frontend/src/app/app.routes.ts`
* `frontend/src/app/core/auth/auth.models.ts`
* `frontend/src/app/core/auth/auth.service.ts`
* `frontend/src/app/core/guards/guards.spec.ts`
* `frontend/src/app/features/administracion/usuarios/pages/users.html`
* `frontend/src/app/features/administracion/usuarios/pages/users.spec.ts`
* `frontend/src/app/features/administracion/usuarios/pages/users.ts`
* `frontend/src/app/features/administracion/usuarios/services/usuarios.service.ts`
* `frontend/src/app/features/compras/compras.routes.ts`
* `frontend/src/app/features/produccion/produccion.routes.ts`
* `frontend/src/app/features/saas/admin/suscripcion/suscripcion.html`
* `frontend/src/app/features/saas/admin/suscripcion/suscripcion.ts`
* `frontend/src/app/features/saas/data/saas-api.service.ts`
* `frontend/src/app/features/saas/data/saas.models.ts`
* `frontend/src/app/features/saas/public/registro-empresa.ts`
* `frontend/src/app/features/saas/shared/pago-saas.ts`
* `frontend/src/app/layout/sidebar/sidebar-menu.config.ts`
* `frontend/src/app/layout/sidebar/sidebar.ts`
* `frontend/src/app/routes.spec.ts`
