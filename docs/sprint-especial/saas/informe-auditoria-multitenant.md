# Informe Técnico de Auditoría SaaS Multi-Tenant: Rama `ev-H` (Versión Actualizada)

**Proyecto:** NexoMRP - Sistema de Planificación de Recursos de Manufactura  
**Rama:** `ev-H` (HEAD en commit `4dd302c`)  
**Fecha de Auditoría:** 27 de Octubre de 2026  
**Objetivo:** Analizar de forma exhaustiva el backend, las migraciones Flyway (V1 a V30), el modelo de aislamiento y los 5 flujos de negocio del multi-tenant SaaS solicitados:
1. Compra de membresía / planes de suscripción.
2. Cuestionarios de compra / onboarding.
3. Pasarela de pago.
4. Habilitación y auto-aprovisionamiento del Administrador del Tenant (`TENANT_ADMIN`).
5. Control de visibilidad y acceso a módulos habilitados según el plan/servicio pagado.

---

## 1. Resumen Ejecutivo de la Versión Actual (`4dd302c`)

Tras realizar el `git pull origin ev-H`, la rama incorporó **42 nuevos commits** que introdujeron avances sustanciales respecto a la versión previa:
- **Migraciones Flyway:** Se cuenta ahora con 30 migraciones (hasta `V30__lock_superadmin_seed_credential.sql`), incluyendo `V19`, `V20` (definición de los 4 planes oficiales: `GRATIS`, `BASICO`, `INTERMEDIO`, `AVANZADO`), `V21`-`V27` (Stripe Payment Intents, comprobantes QR únicos y auditoría) y `V28`-`V29` (solicitudes de upgrade de plan).
- **Aislamiento Multi-Tenant Core:** Se implementó `TenantEntity` con la anotación `@org.hibernate.annotations.TenantId` de Hibernate 6 y el resolver `TenantIdentifierResolver`. El conjunto de pruebas `MultiTenantIsolationIntegrationTest` (15 pruebas de aislamiento) **pasa al 100% (BUILD SUCCESS)**.
- **Flujos Implementados:** Existe backend para consulta de planes, registro empresarial, pasarela Stripe (real y simulada), pasarela QR Simple con validación de comprobante bancario, auditoría de pagos y flujo de upgrade de plan para usuarios autenticados.

### Diagnóstico de las Brechas Pendientes:
1. **Cuestionarios de Compra:** **NO EXISTEN**. No hay esquema en base de datos ni formularios en frontend para perfilamiento fabril o preguntas de onboarding.
2. **Gating de Módulos por Plan:** **NO EXISTE**. Aunque el sistema restringe límites cuantitativos (usuarios, artículos, almacenes) e inactividad por falta de pago (`HTTP 402`), **no existe control cualitativo de módulos**. Un administrador de una empresa con Plan `GRATIS` o `BASICO` puede ver y utilizar el 100% de los módulos del sistema (MRP, Demanda, MPS, Compras, Proveedores, Reportes), porque el sidebar de Angular muestra todo a los administradores y el backend no filtra endpoints por plan.
3. **Desconexión en el Registro Inicial:** La pantalla pública `/registro-empresa` no permite pagar planes de suscripción ni seleccionar pasarela; fuerza a todos los usuarios a un Trial de 14 días con valores fijos y datos dummy. El pago solo está disponible como upgrade tras haber iniciado sesión.
4. **Fallas de Compilación / Tests:** `pom.xml` exige `<java.version>25</java.version>` (incompatible con JDK 21 estándar a menos que se fuerce el compilador), y 6 pruebas en `SaasIntegrationTest` fallan por la modificación reciente del Plan Gratis a Trial de 14 días.

---

## 2. Evaluación Detallada de los 5 Flujos Críticos

### Flujo 1: Compra de Membresía / Planes de Suscripción

| Componente | Estado | Detalle Técnico |
| :--- | :---: | :--- |
| **Base de Datos (DDL)** | **COMPLETO** | Tablas `plan_suscripcion` y `suscripcion_empresa` con 4 planes (`GRATIS`, `BASICO`, `INTERMEDIO`, `AVANZADO`), cuotas de recursos, soporte de facturación `MENSUAL` y `ANUAL` (-20% de descuento) y estados de suscripción (`ACTIVA`, `PENDIENTE_VERIFICACION`, `VENCIDA`, `SUSPENDIDA`, `CANCELADA`). |
| **Backend API** | **COMPLETO** | `SaasController` expone `GET /api/saas/planes`, `POST /api/saas/registro`, `GET /api/saas/mi-suscripcion`, `POST /api/saas/upgrade`. |
| **Frontend UI (Planes)** | **COMPLETO** | Página pública `/planes` (`planes.ts`) con selector Mensual/Anual, tarjetas interactivas de los 4 planes, cálculo de ahorro y características detalladas. |
| **Frontend UI (Suscripción)** | **COMPLETO** | Página interna `/administracion/suscripcion` (`suscripcion.ts`) con barras de progreso de consumo de recursos y modal `upgrade-plan-dialog.ts`. |
| **Integración Registro <-> Planes** | **INCOMPLETO** | Al presionar "Elegir plan" en `/planes`, se redirige a `/registro-empresa?planId=...`, pero la pantalla de registro **ignora los parámetros** y fuerza `planId: 4` (Trial de 14 días). |

---

### Flujo 2: Cuestionarios de Compra / Onboarding de Empresa

| Componente | Estado | Detalle Técnico |
| :--- | :---: | :--- |
| **Base de Datos (DDL)** | **NO EXISTE** | Ninguna de las 30 migraciones contiene tablas para preguntas, cuestionarios ni respuestas de perfilamiento fabril. |
| **Backend (Java)** | **NO EXISTE** | No hay controladores, DTOs ni entidades para guardar información sobre el tipo de producción, turnos, maquinaria, horizonte MRP deseado o configuración inicial de almacenes. |
| **Frontend (Angular)** | **NO EXISTE** | La vista de registro (`registro-empresa.ts`) solo solicita 4 campos personales (`adminNombre`, `adminApellido`, `adminEmail`, `adminPassword`). No existe ningún asistente o cuestionario paso a paso. |

---

### Flujo 3: Pasarela de Pago

| Componente | Estado | Detalle Técnico |
| :--- | :---: | :--- |
| **Stripe (Tarjeta de Crédito/Débito)** | **COMPLETO** | `StripePaymentService` implementa `crearPaymentIntent` y `verificarIntento`. Funciona tanto con Stripe real como con mock simulado para pruebas locales/CI. |
| **QR Simple / Transferencia Bancaria** | **COMPLETO** | `GET /api/saas/pagos/info-qr` genera el payload con banco, cuenta, monto y glosa única `NEXO-{NIT}-{PLAN}`. `validarPago` verifica formato del comprobante y unicidad en BD. |
| **Aprobación / Rechazo SuperAdmin** | **COMPLETO** | Endpoints `aprobar-pago` y `rechazar-pago` en `SaasController` permiten al SuperAdmin validar depósitos QR con auditoría completa en `saas_pago_auditoria`. |
| **Frontend (Componente de Pago)** | **COMPLETO** | `PagoSaasComponent` (`pago-saas.ts`) soporta selector de método (Tarjeta Stripe, QR con generación de imagen en vivo vía librería `qrcode`, y Transferencia). |
| **Integración en el Alta Inicial** | **INCOMPLETO** | El componente de pago solo está montado en el diálogo de *Upgrade* dentro de la administración. **No está disponible en el registro público inicial**. |
| **Webhooks Asíncronos** | **FALTANTE** | No existe endpoint público para recibir eventos asíncronos de Stripe (`payment_intent.succeeded`). |

---

### Flujo 4: Habilitación y Auto-Aprovisionamiento del Admin del Tenant

| Componente | Estado | Detalle Técnico |
| :--- | :---: | :--- |
| **Creación Atómica de Empresa y Admin** | **COMPLETO** | `SaasService.registrarEmpresa` crea en una transacción: la entidad `Empresa`, la `SuscripcionEmpresa`, la `ConfiguracionUiEmpresa` y el `Usuario` con `tipo_usuario = 'TENANT_ADMIN'`. |
| **Asignación de Roles** | **COMPLETO** | Asigna automáticamente el rol `ADMINISTRADOR` de la empresa mediante `rolBaseService.asegurarRol(...)`. |
| **Semillado de Datos Iniciales** | **COMPLETO** | Ejecuta `saasEmpresaSeeder.seedEmpresaNueva(empresaId)` para inicializar calendario laboral y parámetros del sistema específicos del tenant. |
| **Entrega de Sesión Inmediata** | **COMPLETO** | Retorna el JWT token y `LoginResponse` para autenticar automáticamente al nuevo admin y llevarlo al `/dashboard`. |
| **Control de Cuota `max_usuarios`** | **COMPLETO** | `LimiteService.validarAltaUsuario()` rechaza con `LimitePlanExcedidoException` si el admin intenta crear más usuarios que los permitidos por su plan. |

---

### Flujo 5: Módulos Habilitados según el Plan/Membresía Pagado

| Componente | Estado | Detalle Técnico |
| :--- | :---: | :--- |
| **Control Cuantitativo de Recursos** | **COMPLETO** | `LimiteService` bloquea exitosamente altas de usuarios, artículos y almacenes cuando se alcanza la cuota máxima del plan. |
| **Bloqueo por Suscripción Inactiva** | **COMPLETO** | `SuscripcionInterceptor` devuelve `HTTP 402 Payment Required` en todas las rutas de negocio si la suscripción de la empresa está vencida, suspendida o pendiente de verificación. |
| **Definición Plan <-> Módulos en BD** | **NO EXISTE** | No existe una tabla intermedia que defina qué módulos específicos le corresponden a cada plan (ej. `plan_modulo`). |
| **Gating de Módulos en Backend (APIs)** | **NO EXISTE** | No hay interceptores ni anotaciones que verifiquen si el tenant tiene contratado un módulo específico (ej. Demanda, MPS, MRP, Reportes). Un tenant en plan Básico puede invocar la API del motor MRP sin restricción. |
| **Ocultamiento de Menús en Sidebar** | **NO EXISTE** | En `sidebar-menu.config.ts`, la función `isNavItemVisible()` tiene la regla: `if (userRoles.includes('ADMINISTRADOR')) return true;`. El admin de una empresa BÁSICA ve todos los menús del sistema. |
| **Guards de Módulos por Ruta en Angular** | **NO EXISTE** | Las rutas de Angular (`app.routes.ts`) no cuentan con un guard que verifique si la empresa tiene contratado el módulo al que pertenece la URL. |

---

## 3. Matriz de Estado: ¿Qué Funciona y Qué No Funciona?

```
┌──────────────────────────────────────────────────────────────┬────────────┐
│ Funcionalidad / Módulo                                       │ Estado     │
├──────────────────────────────────────────────────────────────┼────────────┤
│ Aislamiento multi-tenant Hibernate 6 (@TenantId)             │ FUNCIONA   │
│ Catálogo de Planes en Base de Datos y Backend API            │ FUNCIONA   │
│ Vista pública de selección de planes (/planes)               │ FUNCIONA   │
│ Pasarela Stripe (tarjeta con PaymentIntents y Mock)          │ FUNCIONA   │
│ Pasarela QR Bancario (validación de comprobante y payload)   │ FUNCIONA   │
│ Aprobación/Rechazo de pagos QR por SUPER_ADMIN con auditoría │ FUNCIONA   │
│ Auto-aprovisionamiento atómico del Tenant y TENANT_ADMIN     │ FUNCIONA   │
│ Control de límites de usuarios, artículos y almacenes        │ FUNCIONA   │
│ Bloqueo por falta de pago / vencimiento (HTTP 402)           │ FUNCIONA   │
│ Modal de Upgrade de plan en administración (/suscripcion)    │ FUNCIONA   │
├──────────────────────────────────────────────────────────────┼────────────┤
│ Compra de planes de pago desde el registro público           │ NO FUNCIONA│
│ Cuestionarios de compra / onboarding fabril                  │ NO EXISTE  │
│ Control de acceso cualitativo a módulos en backend           │ NO EXISTE  │
│ Ocultamiento de módulos no contratados en el sidebar         │ NO EXISTE  │
│ Protección de rutas de módulos por plan en frontend          │ NO EXISTE  │
│ Webhook público automatizado para Stripe                     │ NO EXISTE  │
│ Compatibilidad directa de Maven con Java 21 sin flags        │ REQUIERE FIX│
│ 6 pruebas de SaasIntegrationTest (por cambio a Trial 14d)    │ REQUIERE FIX│
└──────────────────────────────────────────────────────────────┴────────────┘
```

---

## 4. Modificaciones Necesarias para Completar el Sistema

Para que el multi-tenant cumpla al 100% con los requerimientos planteados, se deben aplicar las siguientes modificaciones:

### 1. Control Cualitativo de Módulos según Membresía (Prioridad Alta)
* **Base de Datos (Flyway `V31__plan_modulos.sql`):**
  Crear la tabla `plan_modulo`:
  ```sql
  CREATE TABLE plan_modulo (
      id_plan BIGINT NOT NULL REFERENCES plan_suscripcion(id_plan) ON DELETE CASCADE,
      modulo VARCHAR(50) NOT NULL,
      PRIMARY KEY (id_plan, modulo)
  );
  -- Módulos del Plan GRATIS: CATALOGO, INVENTARIOS
  -- Módulos del Plan BASICO: CATALOGO, INVENTARIOS, PRODUCCION_BASICA
  -- Módulos del Plan INTERMEDIO: CATALOGO, INVENTARIOS, DEMANDA_MPS, MOTOR_MRP, REPORTES
  -- Módulos del Plan AVANZADO: Todos los anteriores + NOTIFICACIONES + REPORTES_IA
  ```
* **Backend:**
  - Incluir la lista de `modulos` activos en los claims de `JwtTokenService` y en el DTO de respuesta de `/api/auth/me`.
  - Crear la anotación `@RequiresPlanModule("MOTOR_MRP")` e implementarla mediante un Aspect o HandlerInterceptor en Spring Boot que devuelva `403 Forbidden` si la empresa no cuenta con el módulo.
* **Frontend:**
  - En `sidebar-menu.config.ts`, agregar a cada `NavItem` o `NavGroup` la propiedad `requiredModule?: string`.
  - Modificar `isNavItemVisible()` para condicionar la visibilidad no solo al rol de administrador, sino a que el módulo requerido esté presente en los módulos contratados por el tenant.
  - Añadir `planModuleGuard` en `app.routes.ts` para bloquear el acceso directo por URL.

### 2. Implementación de Cuestionarios de Compra y Onboarding (Prioridad Alta)
* **Base de Datos:**
  Crear tabla `cuestionario_onboarding`:
  ```sql
  CREATE TABLE cuestionario_onboarding (
      id_cuestionario BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
      id_empresa BIGINT NOT NULL REFERENCES empresa(id_empresa) ON DELETE CASCADE,
      tamano_empresa VARCHAR(50),
      tipo_manufactura VARCHAR(50),
      horizonte_semanas INT DEFAULT 12,
      turnos_trabajo INT DEFAULT 1,
      respuestas_adicionales JSONB,
      creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
  );
  ```
* **Frontend:**
  - Convertir el registro en un wizard de 3 pasos:
    1. **Paso 1: Credenciales y Empresa** (Razón social, NIT real, datos del admin).
    2. **Paso 2: Cuestionario de Onboarding** (Preguntas sobre rubro, tipo de producción, capacidad, turnos y horizonte).
    3. **Paso 3: Pago** (Integrar el componente `app-pago-saas` directamente en el registro si se seleccionó un plan de pago).

### 3. Habilitación de Pasarela de Pago en el Registro Inicial (Prioridad Alta)
* Modificar `registro-empresa.ts` para que lea los `queryParams` (`planId`, `periodo`).
* Si el `planId` seleccionado es un plan de pago (`BASICO`, `INTERMEDIO`, `AVANZADO`), mostrar `app-pago-saas` antes de enviar el formulario para capturar el `paymentIntentId` o la referencia del comprobante QR.

### 4. Ajustes Técnicos Menores de Estabilidad
* **`backend/pom.xml`:** Cambiar `<java.version>25</java.version>` a `<java.version>21</java.version>` para permitir compilación directa en entornos de desarrollo estándar.
* **`SaasIntegrationTest`:** Alinear las aserciones de las 6 pruebas que esperan suscripción permanente vs los 14 días de prueba del Trial.
