# Plan de Acción Técnico por Fases: SaaS Multi-Tenant y Experiencia del Cliente

**Proyecto:** NexoMRP - Sistema MRP Monolito Modular  
**Rama:** `ev-H`  
**Fecha:** 27 de Octubre de 2026  
**Documento de Referencia:** `informe_multi_tenant_ev_h.md`  

---

## Resumen Ejecutivo del Plan

Este plan aborda y soluciona de forma exhaustiva las brechas técnicas detectadas en la auditoría SaaS Multi-Tenant:
1. **Estabilidad de Pruebas:** Alinear los tests de integración con la regla de negocio del **Plan Gratis como Trial de 14 días**.
2. **Gating Cualitativo de Módulos:** Crear la estructura de base de datos (`plan_modulo`), seguridad backend (JWT + Interceptor) y frontend (Sidebar + Guards) para restringir el acceso a los módulos según el plan contratado.
3. **Cuestionario de Onboarding Ágil y Funcional:** Capturar el perfil fabril real (días laborales, turnos, horizonte MRP, rubro) para alimentar directamente la parametrización de fábrica del tenant.
4. **Experiencia del Cliente en el Registro:** Reconstruir la pantalla pública de registro como un **Wizard de 3 Pasos** conectado a `/planes`, con datos empresariales reales y pasarela de pago (Stripe y QR bancario).

---

## Fase 1: Estabilidad Inmediata y Base de Datos (Flyway)

### 1.1. Ajuste de Compatibilidad y Tests
* **Archivo:** `backend/pom.xml`
  * Fijar la versión de compilación en Java 21: `<java.version>21</java.version>` para permitir compilación estándar limpia tanto en JDK 21 como 25.
* **Archivo:** `backend/src/test/java/bo/edu/uagrm/nexomrp/saas/SaasIntegrationTest.java`
  * Actualizar las 6 aserciones que fallaban por esperar suscripción permanente.
  * Validar explícitamente:
    * `suscripcion.getFechaFin().isEqual(LocalDate.now().plusDays(14))`
    * `suscripcion.getMetodoPago().equals("TRIAL_14_DIAS")`
  * **Criterio de Éxito:** `./mvnw -B -ntp test -Dtest=SaasIntegrationTest` pasa al 100% (41 de 41 pruebas en verde).

### 1.2. Migraciones Flyway
* **Archivo:** `backend/src/main/resources/db/migration/V31__plan_modulos_gating.sql`
  * Crear tabla `plan_modulo`:
    ```sql
    CREATE TABLE IF NOT EXISTS plan_modulo (
        id_plan BIGINT NOT NULL,
        modulo VARCHAR(50) NOT NULL,
        PRIMARY KEY (id_plan, modulo),
        CONSTRAINT fk_plan_modulo_plan FOREIGN KEY (id_plan)
            REFERENCES plan_suscripcion(id_plan) ON DELETE CASCADE
    );
    CREATE INDEX IF NOT EXISTS idx_plan_modulo_plan ON plan_modulo(id_plan);
    ```
  * Insertar matriz de capacidades:
    * **GRATIS (Trial 14d):** `CATALOGO`, `INVENTARIOS`.
    * **BASICO ($9):** `CATALOGO`, `INVENTARIOS`, `PRODUCCION_BASICA`.
    * **INTERMEDIO ($19):** `CATALOGO`, `INVENTARIOS`, `PRODUCCION_BASICA`, `DEMANDA_PEDIDOS`, `MPS`, `MOTOR_MRP`, `PROVEEDORES`, `REPORTES`.
    * **AVANZADO ($35):** Todo lo anterior + `NOTIFICACIONES` + `REPORTES_IA`.

* **Archivo:** `backend/src/main/resources/db/migration/V32__cuestionario_onboarding.sql`
  * Crear tabla `cuestionario_onboarding`:
    ```sql
    CREATE TABLE IF NOT EXISTS cuestionario_onboarding (
        id_cuestionario BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
        id_empresa BIGINT NOT NULL UNIQUE,
        rubro VARCHAR(100) NOT NULL,
        dias_laborales INT NOT NULL DEFAULT 5,
        turnos_trabajo INT NOT NULL DEFAULT 1,
        horizonte_semanas INT NOT NULL DEFAULT 12,
        tipo_manufactura VARCHAR(50) NOT NULL DEFAULT 'POR_LOTES',
        tamano_personal VARCHAR(50),
        creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT fk_cuestionario_empresa FOREIGN KEY (id_empresa)
            REFERENCES empresa(id_empresa) ON DELETE CASCADE
    );
    CREATE INDEX IF NOT EXISTS idx_cuestionario_empresa ON cuestionario_onboarding(id_empresa);
    ```

---

## Fase 2: Backend - Gating de Módulos, Onboarding y Semillado

### 2.1. Entidades y Repositorios
* Crear entidad y repositorio JPA `PlanModulo` / `PlanModuloRepository` (o métodos de consulta en `PlanSuscripcionRepository`).
* Crear entidad y repositorio JPA `CuestionarioOnboarding` / `CuestionarioOnboardingRepository`.

### 2.2. Semillado Paramétrico Inteligente
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasEmpresaSeeder.java`
  * Recibir los parámetros del cuestionario (`diasLaborales`, `horizonteSemanas`).
  * En `CalendarioFabrica`: si `diasLaborales == 6`, configurar los sábados como días laborables para el tenant; si es `5`, únicamente lunes a viernes.
  * En `ParametroSistema`: configurar el horizonte de planificación del MRP según `horizonteSemanas` (ej. 8, 12 ó 24 semanas).

### 2.3. Lógica de Registro y Módulos en `SaasService`
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/dto/SaasDtos.java`
  * Agregar datos del onboarding a `RegistroEmpresaRequest`: `rubro`, `diasLaborales`, `turnosTrabajo`, `horizonteSemanas`, `tipoManufactura`.
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/service/SaasService.java`
  * Persistir el `CuestionarioOnboarding` en la misma transacción del alta empresarial.
  * Implementar `List<String> obtenerModulosPorEmpresa(Long empresaId)`.

### 2.4. Seguridad de Módulos (JWT y Gating de APIs)
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/auth/JwtTokenService.java`
  * Inyectar el claim `"modulos"` en el token JWT con los códigos de módulos habilitados para el plan de la empresa.
  * Para usuarios con rol `ADMINISTRADOR`: filtrar los permisos asignados para que **únicamente incluyan permisos pertenecientes a los módulos contratados**.
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/auth/AuthDtos.java`
  * Agregar `Set<String> modulos` a `CurrentUserResponse` (devuelto por `/api/auth/me`).
* **Archivo:** `backend/src/main/java/bo/edu/uagrm/nexomrp/saas/security/PlanModuleInterceptor.java`
  * Interceptar peticiones hacia:
    * `/api/mrp/**` $\rightarrow$ requiere `MOTOR_MRP`
    * `/api/mps/**` $\rightarrow$ requiere `MPS`
    * `/api/pedidos-clientes/**` $\rightarrow$ requiere `DEMANDA_PEDIDOS`
    * `/api/proveedores/**` $\rightarrow$ requiere `PROVEEDORES`
    * `/api/reportes/**` $\rightarrow$ requiere `REPORTES`
  * Si la empresa no tiene contratado el módulo, retornar `HTTP 403 Forbidden` (`MODULO_NO_CONTRATADO`).

---

## Fase 3: Frontend - Wizard de Registro en 3 Pasos con Onboarding y Pago

### 3.1. Reconstrucción de `/registro-empresa`
* **Archivo:** `frontend/src/app/features/saas/public/registro-empresa.ts`
  * Implementar el wizard con indicador de progreso:
    * **Paso 1: Empresa y Administrador:** Razón Social, NIT real, Nombre, Apellido, Email, Contraseña.
    * **Paso 2: Cuestionario de Onboarding Ágil:**
      * Rubro (Alimentos, Textil, Metalmecánica, Plásticos, Químico, Madera/Muebles, Otro).
      * Jornada semanal (5 días Lun-Vie | 6 días Lun-Sáb).
      * Turnos de trabajo (1, 2 ó 3 turnos).
      * Horizonte de planificación MRP (8, 12 ó 24 semanas).
    * **Paso 3: Plan y Checkout:**
      * Lee `planId` y `periodo` de la URL provenientes de `/planes`.
      * **Si es Plan Gratis:** Muestra tarjeta del Trial de 14 días ($0) y botón "Crear cuenta e iniciar prueba".
      * **Si es Plan de Pago (`BASICO`, `INTERMEDIO`, `AVANZADO`):**
        * Incrusta el componente `PagoSaasComponent` con selector Tarjeta (Stripe) / QR Bancario.
        * Si paga con QR: genera la imagen con la glosa `NEXO-{NIT}-{PLAN}` y solicita el código de comprobante.
        * Redirección tras QR a pantalla amigable de comprobante registrado en revisión.

---

## Fase 4: Frontend - Gating Visual (Sidebar) y Protección de Rutas

### 4.1. Servicio de Autenticación
* **Archivo:** `frontend/src/app/core/auth/auth.service.ts`
  * Leer y exponer la lista reactiva de módulos contratados por la empresa: `modulos = signal<string[]>([])`.
  * Método helper: `hasModule(modulo: string): boolean`.

### 4.2. Filtrado de Menú Lateral
* **Archivo:** `frontend/src/app/layout/sidebar/sidebar-menu.config.ts`
  * Asignar la propiedad `requiredModule` a los ítems del menú:
    * Catálogo / Artículos / BOM $\rightarrow$ `CATALOGO`
    * Almacenes / Stock / Movimientos $\rightarrow$ `INVENTARIOS`
    * Pedidos de Clientes $\rightarrow$ `DEMANDA_PEDIDOS`
    * MPS y ATP $\rightarrow$ `MPS`
    * Corridas MRP $\rightarrow$ `MOTOR_MRP`
    * Proveedores $\rightarrow$ `PROVEEDORES`
    * Reportes $\rightarrow$ `REPORTES`
    * Notificaciones $\rightarrow$ `NOTIFICACIONES`
  * Modificar `isNavItemVisible()` para que evalúe si la empresa tiene el módulo contratado antes de mostrarlo, impidiendo que el `ADMINISTRADOR` vea módulos no pagados.

### 4.3. Router Guard de Módulos
* **Archivo:** `frontend/src/app/core/guards/plan-module.guard.ts`
  * Crear guard funcional que verifique si el tenant tiene contratado el módulo de la ruta.
  * Si no lo tiene, redirigir a `/administracion/suscripcion?requiereModulo=...` o mostrar diálogo informativo de upgrade.
* **Archivo:** `frontend/src/app/app.routes.ts`
  * Proteger las rutas `/mrp`, `/mps`, `/pedidos-clientes`, `/proveedores` y `/reportes` con el guard.

---

## Fase 5: Verificación Integral End-to-End y Cierre

1. **Pruebas de Backend:**
   * Ejecutar `./mvnw -B -ntp verify` con perfil `test` y perfil `postgres` para validar la secuencia completa de Flyway (V1 a V32).
2. **Pruebas de Frontend:**
   * Ejecutar `npm test` y `npm run build` en el frontend.
3. **Flujo de Negocio Completo:**
   * Registro con Plan Gratis (Trial 14d) $\rightarrow$ Verificar que el menú solo muestre Catálogo e Inventario; MRP y MPS deben estar ocultos y bloqueados.
   * Registro con Plan Intermedio pagado con QR $\rightarrow$ Comprobar generación de comprobante y estado `PENDIENTE_VERIFICACION`.
   * Aprobación del pago por SuperAdmin $\rightarrow$ Verificar que el tenant obtenga acceso inmediato a MRP, MPS y Pedidos.
