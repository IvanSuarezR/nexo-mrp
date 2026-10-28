# HU-49 · Gestión de tres niveles de usuarios

Responsable: Ivan Joel Suarez Rosales · Rama: `ivan` · Depende de HU-48 (empresas y suscripciones).

## Los tres niveles

| Nivel | Quién es | Qué administra | Qué no puede hacer |
|---|---|---|---|
| **Super Admin** | Dueños del software (cuentas de plataforma, sin empresa) | Empresas, planes, suscripciones, pagos y otras cuentas de plataforma | Entrar a los datos operativos de una empresa (artículos, inventario, MRP, reportes, usuarios de la empresa) |
| **Admin** | Cliente que contrató la suscripción (rol `ADMINISTRADOR` en su empresa) | Usuarios y roles de su propia empresa | Ver otra empresa, crear o promover un Super Admin |
| **Usuario** | Cuentas creadas por el Admin | Solo lo que permiten sus roles y permisos | Gestionar usuarios u operar fuera de sus permisos |

El nivel no se guarda en la base: `NivelUsuario.de(usuario)` lo deriva del tipo de cuenta y de
los roles, así un cambio de rol cambia el nivel sin estados que sincronizar. La API lo devuelve en
`nivel` (`SUPER_ADMIN`, `ADMIN`, `USUARIO`) dentro de `/api/auth/me`, del login y de `/api/users`.

## Criterios de aceptación y cómo se cumplen

| # | Criterio | Implementación | Prueba |
|---|---|---|---|
| 1 | Se distinguen los tres niveles | `security/NivelUsuario` + campo `nivel` en las respuestas | `cadaSesionInformaSuNivel` |
| 2 | El Super Admin no accede a datos operativos | `config/tenant/PlataformaAccesoInterceptor`: fuera de `/api/auth`, `/api/saas`, `/api/plataforma`, `/api/users`, `/api/roles`, `/api/system`, `/api/public` responde 403. `TenantInterceptor` ignora `X-Tenant-Id` (y registra el intento). `/api/users` y `/api/roles` le muestran solo cuentas y rol de plataforma | `superAdminNoAccedeADatosOperativos`, `MultiTenantIsolationIntegrationTest` |
| 3 | El Admin crea, consulta, edita y desactiva usuarios de su empresa | `UsuarioService` filtra por `empresaId` del JWT | `adminGestionaUsuariosDeSuEmpresa` |
| 4 | El Admin no crea ni promueve Super Admin | El rol `SUPER_ADMIN` no existe para un Admin (404) y no aparece en `/api/roles` | `adminNoCreaNiPromueveSuperAdmin` |
| 5 | Usuarios regulares limitados a sus permisos | `@PreAuthorize` por rol/permiso y reglas de `SecurityConfig` | `usuarioRegularSoloAccedeASusPermisos` |
| 6 | Validación de empresa en cada operación; lo ajeno se rechaza sin revelar datos | `@TenantId` de Hibernate + consultas por empresa; lo ajeno responde igual que lo inexistente (404) | `solicitudSobreOtraEmpresaSeRechaza`, `scripts/e2e-sprint2.py` (segunda empresa) |
| 7 | El primer Super Admin se provisiona de forma segura | `RolBaseInitializer` lo crea desde `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` (Secret Manager en producción); el registro público solo crea empresas con su Admin | `superAdminAdministraCuentasDePlataforma`, `RolBaseInitializerTest` |
| 8 | Contraseñas con hash y nunca en respuestas | BCrypt; los DTO no tienen campo de contraseña | `respuestasSinContrasenas` |
| 9 | La desactivación corta la sesión y queda al menos un Admin por empresa | `UsuarioActivoTokenValidator` rechaza tokens de cuentas inactivas; `countOtrosAdminsActivos` por empresa y `countOtrosSuperAdminsActivos` para la plataforma | `desactivacionCortaSesionYConservaUnAdmin` |
| 10 | La pantalla muestra nivel, roles y estado y solo acciones permitidas | Columna **Nivel** en Usuarios, insignia de nivel en la barra superior, menú del Super Admin solo con opciones de plataforma | `nivel.guard.spec`, `sidebar-menu.spec` |

Pruebas: `backend/src/test/java/bo/edu/uagrm/nexomrp/security/TresNivelesUsuarioIntegrationTest.java`.

## Frontend

- `core/guards/nivel.guard.ts`: el Super Admin solo abre `/saas-admin`, `/users` y `/perfil`; cualquier
  otra pantalla lo devuelve a la consola. Después del login cada nivel va a su inicio
  (`AuthService.inicio()`).
- Se eliminó el "modo auditar empresa" de la consola SaaS (`TenantAuditContextService`), que
  enviaba `X-Tenant-Id` en todas las peticiones y permitía al Super Admin navegar los datos de
  cualquier empresa.
- Usuarios: para el Admin, los de su empresa con nivel, roles y estado; para el Super Admin,
  "Cuentas de plataforma".

## Provisión del Super Admin

| Entorno | Cómo |
|---|---|
| Local (perfil `local`) | `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` o los valores por defecto de `application-local.yml` |
| PostgreSQL / producción | Variables o secretos `SUPER_ADMIN_EMAIL` y `SUPER_ADMIN_PASSWORD`; sin contraseña la cuenta queda desactivada (perfil `prod`: obligatoria) |

Las cuentas de plataforma adicionales las crea un Super Admin desde **Cuentas de plataforma**;
siempre debe quedar al menos una activa.
