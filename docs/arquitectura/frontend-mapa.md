# Mapa de Arquitectura Frontend - Nexo MRP

> **Guía Técnica de Referencia y Onboarding**  
> **Ubicación:** `frontend/` | **Framework:** Angular 22 (Standalone Components) | **Estilos:** Tailwind CSS v4 + PrimeNG v22  
> **Última actualización:** Tras verificación estricta contra código fuente, rutas reales, roles y endpoints.

---

## 1. Cómo Correr el Proyecto

### 1.1 Requisitos del Sistema
- **Node.js:** Versión 24.x o superior (`node -v`).
- **Angular CLI:** Versión 22.x (`ng version`).
- **Backend Nexo MRP:** API Spring Boot corriendo localmente en `http://localhost:8080` (o accesible según proxy).

### 1.2 Paso a Paso de Instalación y Ejecución

1. **Instalación de Dependencias:**
   ```bash
   cd frontend
   npm install
   ```

2. **Configuración de Licencia de PrimeUI Community License:**
   Copiar la plantilla de ejemplo al archivo privado de licencia:
   ```bash
   cp src/environments/license.example.ts src/environments/license.ts
   ```
   El archivo `src/environments/license.ts` se importa en `src/app/app.config.ts` (`import { PRIMEUI_LICENSE } from '@env/license'`) para inicializar PrimeNG (`providePrimeNG({ license: PRIMEUI_LICENSE })`).  
   - **Comportamiento de compilación:** TypeScript y Angular compilan exitosamente aun con la clave vacía (`export const PRIMEUI_LICENSE = '';`).
   - Sin embargo, para entornos de producción o uso con componentes comerciales de PrimeNG, se debe pegar la clave correspondiente de PrimeUI Community License.
   - > **Nota de Seguridad:** El archivo `license.ts` está expresamente excluido en `.gitignore` y **NUNCA** debe ser commiteado ni subido al repositorio.

3. **Ejecución en Modo Desarrollo:**
   ```bash
   npm start
   ```
   Inicia el servidor local de Angular en `http://localhost:4200`. Utiliza `proxy.conf.json` para reenviar todas las peticiones con prefijo `/api/` hacia `http://localhost:8080`.

4. **Comprobación de Compilación:**
   ```bash
   npm run build
   ```

5. **Validación de Linter y Reglas Arquitectónicas:**
   ```bash
   npm run lint
   ```

6. **Ejecución de Pruebas Unitarias:**
   ```bash
   npm test
   ```
   Ejecuta las pruebas con Vitest en modo un solo paso (`ng test --watch=false`).

---

## 2. Arquitectura General y Principios

### 2.1 Paradigma y Tecnologías Clave
- **Angular 22.1+:** 100% **Standalone Components**, sin módulos (`@NgModule`).
- **Control de Flujo Moderno:** Sintaxis `@if`, `@for`, `@switch` en templates.
- **Reactividad con Signals:** Estado local y compartido gestionado con `signal()`, `computed()`, y `model()`.
- **Estrategia de Detección:** `ChangeDetectionStrategy.OnPush` en componentes de negocio y presentación.
- **Inyección Funcional:** Uso estricto de `inject(Token)` en lugar de inyecciones por constructor.
- **Diseño y Estilos:** Tailwind CSS v4 integrado con variables semánticas (`@theme`) y PrimeNG v22 configurado con el preset empresarial `NexoPreset` (`@core/theme/nexo-preset`).
- **Seguridad y Permisos:** RBAC y permisos granulares controlados en tiempo de compilación y ejecución.

### 2.2 Path Aliases
El proyecto define los siguientes alias en `tsconfig.json` para desacoplar rutas relativas profundas:

| Alias | Ruta en Proyecto | Propósito |
| :--- | :--- | :--- |
| `@core/*` | `src/app/core/*` | Infraestructura global singleton: autenticación, guards, interceptores, permisos. |
| `@shared/*` | `src/app/shared/*` | Recursos transversales compartidos: modelos DTO, directivas, constantes UI, componentes comunes. |
| `@env/*` | `src/environments/*` | Configuración de entorno (`environment.ts`). |

> **Regla de imports:** Dentro de un mismo dominio (por ejemplo, dentro de `features/catalogo/`), los imports entre subfeatures o componentes internos se realizan con **rutas relativas** (`../models/...`, `./services/...`). Nunca se deben cruzar fronteras entre dominios distintos.

### 2.3 Fronteras Arquitectónicas (ESLint)
El archivo `eslint.config.js` implementa `import-x/no-restricted-paths` para asegurar el cumplimiento estricto de la estructura modular por dominios:
1. **Aislamiento entre Dominios (`features/*`):** Ningún dominio puede importar archivos de otro dominio (ej. `catalogo` no puede importar de `inventario`, ni `administracion` de `catalogo`).
2. **Independencia de la Capa Core (`core/*`):** `core/` no puede importar nada desde `features/`.
3. **Independencia de la Capa Shared (`shared/*`):** `shared/` no puede importar nada desde `features/`.
4. **Excepción de Composición:** El dominio `features/dashboard` está exento de la restricción inter-dominio porque actúa como capa de agregación y composición ejecutiva (consume servicios de múltiples dominios para mostrar KPIs).

---

## 3. Estructura Real de Carpetas (`src/app`)

Verificada directamente sobre el sistema de archivos:

```text
frontend/src/app/
├── app.config.ts                      # Configuración raíz de providers, enrutamiento, interceptores y tema PrimeNG
├── app.routes.ts                      # Enrutador raíz: delega a cada dominio con loadChildren y define placeholders
├── app.ts / app.html                  # Shell raíz con <router-outlet>
├── core/                              # Capa de infraestructura singleton
│   ├── auth/                          # AuthService, SessionResetService, modelos de sesión y storage keys
│   ├── guards/                        # Guards funcionales: authGuard, roleGuard, permissionGuard (falla cerrado)
│   ├── interceptors/                  # authInterceptor (inyecta Bearer JWT y maneja errores 401)
│   ├── permissions/                   # Permissions (as const), PermissionKey, AppRole y utilidades de roles
│   └── theme/                         # Preset de PrimeNG (nexo-preset.ts)
├── layout/                            # Layout estructural de la aplicación
│   ├── header/                        # Barra superior de navegación y perfil de usuario
│   ├── sidebar/                       # Sidebar dinámico alimentado por sidebar-menu.config.ts
│   ├── main-layout/                   # Layout principal (Sidebar + Header + RouterOutlet)
│   └── layout.service.ts              # Estado reactivo del layout (colapso de barra lateral)
├── shared/                            # Elementos transversales sin lógica de negocio propia
│   ├── components/                    # Componentes base reutilizables
│   │   ├── modal-base/                # Componente ModalBase para diálogos modales
│   │   └── placeholder/               # Componente PlaceholderFeature para vistas pendientes
│   ├── constants/                     # Constantes comunes de UI (DEFAULT_PAGE_SIZE, SEARCH_DEBOUNCE_MS, etc.)
│   ├── directives/                    # Directivas estructurales (has-role, has-permission)
│   ├── models/                        # Modelos DTO compartidos (almacen, articulo, usuario, saldos, etc.)
│   └── utils/                         # Helpers y utilidades puras (initials.helper)
└── features/                          # Módulos de dominio de negocio
    ├── administracion/                # Dominio de Administración del Sistema
    │   ├── administracion.routes.ts   # Rutas del dominio (montadas en '' en app.routes.ts)
    │   ├── calendario-fabrica/        # Gestión del calendario laboral y turnos de producción
    │   ├── parametros/                # Configuración global del sistema MRP
    │   └── usuarios/                  # Gestión de usuarios y de roles-permisos
    │       ├── pages/                 # Contiene users.ts y roles-permisos.ts
    │       ├── services/              # usuarios.service.ts y roles.service.ts
    │       └── usuarios.routes.ts     # Exporta USERS_ROUTES y ROLES_PERMISOS_ROUTES
    ├── auth/                          # Dominio de Autenticación
    │   ├── auth.routes.ts             # Rutas públicas (/login)
    │   └── pages/                     # login.ts y login.html
    ├── catalogo/                      # Dominio de Catálogo y Producto
    │   ├── catalogo.routes.ts         # Rutas del dominio (montadas en '' en app.routes.ts)
    │   ├── articulos/                 # Maestro de artículos, categorías y parámetros de planificación
    │   ├── bom/                       # Lista de materiales (BOM), explosión e implosión multinivel
    │   └── unidades-medida/           # Servicios HTTP de unidades de medida (el diálogo reside en articulos/components)
    ├── dashboard/                     # Dominio de Composición Ejecutiva
    │   ├── dashboard.routes.ts        # Rutas del dominio (/dashboard)
    │   ├── components/                # Widgets de KPIs, gráficos de roles y actividad reciente
    │   └── pages/                     # Vista principal ejecutiva (dashboard.ts)
    ├── inventario/                    # Dominio de Almacenamiento y Stock
    │   ├── inventario.routes.ts       # Rutas del dominio con prefijo /inventario/... y redirects
    │   ├── almacenes/                 # Gestión de almacenes físicos y sus ubicaciones internas
    │   └── saldos/                    # Saldos de existencias, registro de movimientos y kardex
    └── perfil/                        # Dominio de Perfil Personal
        ├── perfil.routes.ts           # Rutas del dominio (/perfil)
        └── pages/                     # profile.ts y profile.html
```

---

## 4. Seguridad, Guards y Gestión de Sesión

### 4.1 Guards Funcionales
1. **`authGuard` (`@core/guards/auth.guard`):**  
   Verifica sesión activa en `AuthService`. Protege el layout contenedor principal `''` en `app.routes.ts`. Si no hay token válido, redirige a `/login`.
2. **`roleGuard` (`@core/guards/role.guard`):**  
   Protege rutas basadas en roles. Lee `route.data['roles']` (ej. `ALL_ROLES` o `['ADMINISTRADOR'] as AppRole[]`) y valida contra `auth.hasAnyRole(roles)`.
3. **`permissionGuard` (`@core/guards/permission.guard`):**  
   **Diseñado con política de Fallo Cerrado (Fail-Closed):**
   - Si la ruta no especifica `data.permission`, el acceso es **denegado** inmediatamente y se registra un error en consola.
   - Si declara permiso (ej. `data: { permission: Permissions.ARTICULOS_CONSULTAR }`), valida contra `auth.hasPermission(permission)`.
   - El rol `ADMINISTRADOR` posee bypass natural en `AuthService.hasPermission()`.

### 4.2 Limpieza de Stores Globales (`SessionResetService`)
Dado que los stores con `@Injectable({ providedIn: 'root' })` son singletons que viven durante toda la ejecución de la SPA:
- Para evitar fugas de memoria o contaminación de datos entre diferentes sesiones de usuario al hacer logout, existe `SessionResetService` (`@core/auth/session-reset.service`).
- `core/` **no** importa features. En su lugar, cada Store global inyecta `SessionResetService` y registra su callback de limpieza con el método real `register(() => this.reset())`.
- **Ejemplo real del código (`ArticulosStore` en `catalogo/articulos/services/articulos.store.ts` y `CalendarioStore` en `administracion/calendario-fabrica/services/calendario.store.ts`):**
  ```typescript
  @Injectable({ providedIn: 'root' })
  export class ArticulosStore {
    private readonly sessionReset = inject(SessionResetService);

    constructor() {
      this.sessionReset.register(() => this.reset());
    }

    reset(): void {
      this.articulos.set([]);
      this.loading.set(false);
      this.error.set(null);
      this.q.set('');
      this.page.set(1);
    }
  }
  ```
- Al invocarse `AuthService.logout()`, se llama a `SessionResetService.resetAll()`, ejecutando todos los callbacks `reset()` registrados y limpiando `sessionStorage` (`TOKEN_KEY`, `USER_KEY`).

### 4.3 Menú Lateral Reactivo (`sidebar-menu.config.ts`)
La barra lateral se rige por la configuración centralizada en `sidebar-menu.config.ts`:
- Cada ítem define su etiqueta, ícono, ruta y restricción (`permission` o `roles`).
- **Bypass de Administrador:** Los usuarios con rol `ADMINISTRADOR` visualizan todos los ítems y grupos del menú por diseño.
- Para los demás roles, `isNavItemVisible` evalúa si el usuario cuenta con el permiso requerido o pertenece al rol indicado.
- Un grupo de menú se oculta automáticamente si el usuario no tiene visibilidad sobre ninguno de sus ítems hijos.

---

## 5. Tabla Real de Rutas del Sistema

En `app.routes.ts`, los dominios `administracion` y `catalogo` se cargan bajo `path: ''`, por lo que sus rutas quedan en la raíz (`/users`, `/articulos`, etc.). Solo `inventario` utiliza prefijo `/inventario/...`. La ruta `/login` es pública (sin guard). Las rutas `/dashboard` y `/perfil` solo exigen la sesión del shell: las abre cualquier usuario de empresa, también con roles propios (el Super Admin vuelve a su consola por `nivelGuard`). La lista completa y vigente de rutas, guards y permisos está en `frontend/src/app/routes.spec.ts`.

| URL / Ruta Real | Guard(s) Declarados | Permiso / Roles Requeridos | Feature / Componente | Endpoints Backend Reales Consumidos |
| :--- | :--- | :--- | :--- | :--- |
| `/login` | Ninguno (pública) | Ninguno | `features/auth/pages/login.ts` | `POST /api/auth/login` |
| `/dashboard` | `authGuard` | Sesión (tarjetas según permisos) | `features/dashboard/pages/dashboard.ts` | Composición: `GET /api/users`, `GET /api/articulos`, `GET /api/almacenes`, `GET /api/movimientos`, `GET /api/saldos` |
| `/perfil` | `authGuard` | Sesión | `features/perfil/pages/profile.ts` | `GET /api/auth/me` (a través de `AuthService.currentUser`) |
| **Dominio Administración** | | | | |
| `/users` | `authGuard`, `roleGuard` | `['ADMINISTRADOR']` | `features/administracion/usuarios/pages/users.ts` | `GET /api/users`, `GET /api/users/{id}`, `POST /api/users`, `PUT /api/users/{id}`, `DELETE /api/users/{id}`, `GET /api/roles` |
| `/roles-permisos` | `authGuard`, `roleGuard` | `['ADMINISTRADOR']` | `features/administracion/usuarios/pages/roles-permisos.ts` | `GET /api/roles`, `GET /api/roles/permisos`, `POST /api/roles`, `PUT /api/roles/{id}` |
| `/parametros` | `authGuard`, `roleGuard` | `['ADMINISTRADOR']` | `features/administracion/parametros/pages/parametros.ts` | `GET /api/configuracion`, `PUT /api/configuracion` |
| `/calendario-fabrica` | `authGuard`, `permissionGuard` | `Permissions.PARAMETROS_SISTEMA_CONSULTAR` | `features/administracion/calendario-fabrica/pages/calendario-fabrica.ts` | `GET /api/configuracion/calendario`, `POST /api/configuracion/calendario`, `PUT /api/configuracion/calendario/{id}`, `DELETE /api/configuracion/calendario/{id}` |
| **Dominio Catálogo** | | | | |
| `/articulos` | `authGuard`, `permissionGuard` | `Permissions.ARTICULOS_CONSULTAR` | `features/catalogo/articulos/pages/articulos.ts` | `GET /api/articulos`, `GET /api/articulos/{id}`, `POST /api/articulos`, `PUT /api/articulos/{id}`, `DELETE /api/articulos/{id}`, `PUT /api/articulos/{id}/activar`, `POST /api/articulos/calcular-abc`, `PUT /api/articulos/{id}/clase-abc`, `GET/PUT /api/articulos/{id}/parametros-planificacion`, `GET/POST /api/unidades-medida` |
| `/bom` | `authGuard`, `permissionGuard` | `Permissions.BOM_CONSULTAR` | `features/catalogo/bom/pages/bom.ts` | `GET /api/boms`, `GET /api/boms/{id}`, `POST /api/boms`, `PUT /api/boms/{id}`, `DELETE /api/boms/{id}`, `GET /api/articulos/{id}/explosion`, `GET /api/articulos/{id}/implosion` |
| **Dominio Inventario** | | | | |
| `/inventario/almacenes` | `authGuard`, `permissionGuard` | `Permissions.ALMACENES_CONSULTAR` | `features/inventario/almacenes/pages/almacenes.ts` | `GET /api/almacenes`, `POST /api/almacenes`, `PUT /api/almacenes/{id}`, `DELETE /api/almacenes/{id}`, `GET/POST/PUT/DELETE /api/almacenes/{almacenId}/ubicaciones` |
| `/inventario/saldos` | `authGuard`, `permissionGuard` | `Permissions.INVENTARIO_CONSULTAR` | `features/inventario/saldos/pages/saldos-inventario.ts` | `GET /api/saldos`, `GET /api/movimientos`, `POST /api/movimientos`, `GET /api/almacenes`, `GET /api/almacenes/{id}/ubicaciones`, `GET /api/articulos` |
| **Dominios del Sprint 2 y del Sprint Especial** | | | | |
| `/compras/proveedores` | `authGuard`, `permissionGuard`, `planModuleGuard` | `PROVEEDORES_CONSULTAR` · módulo `PROVEEDORES` | `features/compras/proveedores/pages/proveedores.ts` | `/api/proveedores` (+ artículos suministrados) |
| `/produccion/pedidos-clientes` | `authGuard`, `permissionGuard`, `planModuleGuard` | `PEDIDOS_CONSULTAR` · módulo `DEMANDA_PEDIDOS` | `features/produccion/pedidos-clientes/pages/pedidos-clientes.ts` | `/api/pedidos-clientes` |
| `/produccion/mps` y `/produccion/mps/atp` | `authGuard`, `permissionGuard`, `planModuleGuard` | `MPS_CONSULTAR` · módulo `MPS` | `features/produccion/mps/pages/mps.ts` | `/api/mps`, `/api/mps/consolidar`, `/api/mps/atp` |
| `/mrp/ejecucion`, `/mrp/politicas-lote`, `/mrp/pegging` | `authGuard`, `permissionGuard`, `planModuleGuard` | `MRP_CONSULTAR` · módulo `MOTOR_MRP` | `features/mrp/*` | `/api/mrp/**` |
| `/reportes` | `authGuard`, `permissionGuard`, `planModuleGuard` | `REPORTES_CONSULTAR` · módulo `REPORTES` (pestaña de voz solo con `REPORTES_IA`) | `features/reportes/pages/informes.component.ts` | `/api/reportes/**` (catálogo, QBE, BI, asistente) |
| `/notificaciones` | `authGuard`, `permissionGuard` | `NOTIFICACIONES_CONSULTAR` | `features/notificaciones/pages/notificaciones.ts` | `/api/notificaciones/**` |
| `/bitacora` | `authGuard`, `roleGuard` | `ADMINISTRADOR`, `SUPER_ADMIN` | `features/administracion/bitacora` | `/api/auditoria/**` |
| `/respaldos` | `authGuard`, `roleGuard`, `planModuleGuard` | `ADMINISTRADOR` · módulo `RESPALDOS` | `features/administracion/respaldos` | `/api/respaldos/**` |
| `/personalizacion` | `authGuard`, `roleGuard` | `ADMINISTRADOR` | `features/administracion/personalizacion` | `/api/tenant/ui-config` |
| `/administracion/suscripcion` | `authGuard`, `roleGuard` | `ADMINISTRADOR` | `features/saas/admin/suscripcion` | `/api/saas/**` |
| `/saas-admin/tenants` | `authGuard`, `superAdminGuard` | `SUPER_ADMIN` | `features/saas/admin/tenants-dashboard` | `/api/saas/superadmin/**` |

Las páginas *placeholder* se retiraron: los módulos sin backend no tienen ruta ni entrada en el menú.

---

## 6. Alias y Redirecciones Reales en Código

Lista exhaustiva de los redireccionamientos registrados en el enrutador:

| Ruta Origen | Redirección Destino | Archivo Fuente | Motivo |
| :--- | :--- | :--- | :--- |
| `/` | `/dashboard` | `app.routes.ts` | Redirección por defecto al entrar a la aplicación |
| `/profile` | `/perfil` | `app.routes.ts` | Compatibilidad con enlace en inglés |
| `/almacenes` | `/inventario/almacenes` | `inventario.routes.ts` | Redirección de compatibilidad para ruta directa sin prefijo |
| `/inventario` | `/inventario/saldos` | `inventario.routes.ts` | Redirección de conveniencia para la raíz del módulo |
| `/saldos` | `/inventario/saldos` | `inventario.routes.ts` | Redirección de compatibilidad para ruta directa sin prefijo |
| `/**` | `''` (hacia `/dashboard`) | `app.routes.ts` | Captura de rutas no encontradas (wildcard) |

> **Aclaración Importante:** Las URLs `/users`, `/roles-permisos`, `/parametros`, `/calendario-fabrica`, `/articulos` y `/bom` **NO** son redirecciones; son las **rutas directas y definitivas** configuradas en sus respectivos archivos de dominio. Asimismo, la ruta `/movimientos` no existe en ningún archivo `*.routes.ts`.

---

## 7. Comparativa Sidebar vs. Rutas

En `sidebar-menu.config.ts`, todos los enlaces activos apuntan a rutas válidas o redirecciones existentes en el sistema:

| Ítem en Sidebar | Ruta Enlazada | Estado en el Enrutador |
| :--- | :--- | :--- |
| Tablero | `/dashboard` | Ruta activa |
| Usuarios | `/users` | Ruta activa |
| Roles y permisos | `/roles-permisos` | Ruta activa |
| Parámetros | `/parametros` | Ruta activa |
| Calendario | `/calendario-fabrica` | Ruta activa |
| Artículos | `/articulos` | Ruta activa |
| Estructuras (BOM) | `/bom` | Ruta activa |
| Proveedores | `/proveedores` | Ruta placeholder |
| Solicitudes Compra | `/solicitudes-compra` | Ruta placeholder |
| Órdenes de Compra | `/ordenes-compra` | Ruta placeholder |
| Almacenes | `/almacenes` | Redirecciona a `/inventario/almacenes` |
| Saldos de inventario | `/inventario/saldos` | Ruta activa |
| Pedidos Clientes | `/pedidos-clientes` | Ruta placeholder |
| Demanda y MPS | `/mps` | Ruta placeholder |
| ATP (Promesa) | `/atp` | Ruta placeholder |
| Órdenes Producción | `/ordenes-produccion` | Ruta placeholder |
| Registrar Consumo | `/registrar-consumo` | Ruta placeholder |
| Reportes | `/reportes` | Ruta placeholder |

> **Nota sobre rutas obsoletas de diseño:**  
> En versiones previas de la documentación se mencionaban rutas como `/demanda-mps`, `/parametros-planificacion` o rutas prefijadas con `/compras/...`. Ninguna de esas rutas existe en `sidebar-menu.config.ts` ni en los archivos de rutas actuales. Cualquier intento de navegar a ellas será capturado por el wildcard `**`.

---

## 8. Catálogo Canónico de Permisos y Roles Vigentes

### 8.1 Roles del Sistema (`AppRole`)
Copia exacta de la definición en `@core/permissions/role.model`:
```typescript
export type AppRole =
  | 'ADMINISTRADOR'
  | 'PLANIFICADOR'
  | 'COMPRADOR'
  | 'ALMACENERO'
  | 'JEFE_PRODUCCION'
  | 'OPERADOR_DE_PLANTA';
```

### 8.2 Permisos del Sistema (`Permissions`)
Los permisos se encuentran centralizados en `@core/permissions/permission.constants` (`src/app/core/permissions/permission.constants.ts`).  
Se estructuran bajo una convención estricta de prefijos por módulo funcional y sufijos de acción:

- **Prefijos de Dominio:**
  - `ALMACENES_`: Operaciones sobre almacenes físicos.
  - `ARTICULOS_`: Operaciones sobre el catálogo de artículos y materiales.
  - `BOM_`: Operaciones sobre listas de materiales y estructuras de producto.
  - `INVENTARIO_`: Operaciones sobre saldos, existencias y movimientos.
  - `PARAMETROS_SISTEMA_`: Operaciones sobre configuración general y calendario de fábrica.
  - Usuarios y roles no dependen de un permiso: son del Admin (`hasRole`).
- **Sufijos de Acción:** `_CONSULTAR`, `_CREAR`, `_EDITAR`, `_DESACTIVAR`.

> **Regla de Sincronización Backend-Frontend:** Un permiso nuevo **debe existir primero en el backend** (declarado en Spring Security y sembrado en la base de datos vía migraciones Flyway). Posteriormente se incorpora al objeto `Permissions` en `permission.constants.ts` para su uso en rutas y componentes.

---

## 9. Guía Paso a Paso: Cómo Implementar un Caso de Uso Nuevo

Sigue este flujo estándar (basado en el patrón de la feature **Almacenes**):

### Paso 1: Modelo DTO
Si la entidad es consumida exclusivamente dentro del dominio, crea la interfaz en `features/{dominio}/{feature}/models/{entidad}.model.ts`. Si es una entidad compartida por varios dominios (como `Almacen` o `Articulo`), ubícala en `shared/models/{entidad}.model.ts`.

### Paso 2: Servicio HTTP
Ubícalo en `features/{dominio}/{feature}/services/{feature}.service.ts`.
- Construye la URL base usando `environment.apiUrl`:
  ```typescript
  import { Injectable, inject } from '@angular/core';
  import { HttpClient } from '@angular/common/http';
  import { Observable } from 'rxjs';
  import { environment } from '@env/environment';
  import { MiEntidad } from '@shared/models/mi-entidad.model';

  @Injectable({ providedIn: 'root' })
  export class MiEntidadService {
    private readonly http = inject(HttpClient);
    private readonly baseUrl = `${environment.apiUrl}/api/mi-entidad`;

    getTodos(): Observable<MiEntidad[]> {
      return this.http.get<MiEntidad[]>(this.baseUrl);
    }
  }
  ```

### Paso 3: Store Reactivo con Signals
Crea `features/{dominio}/{feature}/services/{feature}.store.ts`.
- Maneja señales para items, carga, errores, filtros y paginación (`DEFAULT_PAGE_SIZE` de `@shared/constants/ui.constants`).
- Si el store tiene `providedIn: 'root'`, inyecta `SessionResetService` y regístralo con `register(() => this.reset())` para limpiar el estado al logout. Si el store es a nivel de componente (`providers: [MiStore]`), la instancia se destruirá automáticamente al desmontar el componente.

### Paso 4: Componente de Página
Crea `features/{dominio}/{feature}/pages/{feature}.ts` y su plantilla HTML:
- Usa `ChangeDetectionStrategy.OnPush` y `standalone: true`.
- Inyecta `AuthService` y evalúa permisos granulares con `auth.hasPermission(Permissions.MI_PERMISO)`.
- Si incluye buscador, aplica debounce usando `SEARCH_DEBOUNCE_MS`.

### Paso 5: Componentes y Diálogos
Crea componentes de presentación o subdiálogos en `features/{dominio}/{feature}/components/`:
- Para confirmaciones destructivas, utiliza `ConfirmationService` de PrimeNG o un diálogo modal bien integrado en la UI (nunca `window.confirm`).

### Paso 6: Archivo de Rutas de la Feature
Crea `features/{dominio}/{feature}/{feature}.routes.ts`:
```typescript
import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const MI_FEATURE_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/mi-feature').then((m) => m.MiFeaturePage),
    canActivate: [permissionGuard],
    data: { permission: Permissions.MI_PERMISO_CONSULTAR },
  },
];
```

### Paso 7: Registrar en las Rutas del Dominio
En `features/{dominio}/{dominio}.routes.ts`:
```typescript
{
  path: 'mi-feature',
  loadChildren: () => import('./mi-feature/mi-feature.routes').then((m) => m.MI_FEATURE_ROUTES),
}
```

> **Determinación de la URL Final según el Montaje del Dominio:**  
> La URL visible en el navegador depende de cómo se monte el archivo `{dominio}.routes.ts` en `app.routes.ts`:
> - Si el dominio se monta con `path: ''` (como `administracion` y `catalogo`), la URL resultante es directa: `/mi-feature` (ej. `/articulos`, `/users`).
> - Si el dominio se monta con prefijo (como `inventario` con `path: ''` pero subrutas prefijadas `inventario/almacenes`), la URL resultante incluye el prefijo: `/inventario/mi-feature`.

### Paso 8: Entrada en el Menú Lateral
En `layout/sidebar/sidebar-menu.config.ts`, agrega el ítem dentro del grupo correspondiente usando la URL final correspondiente:
```typescript
{
  label: 'Mi Feature',
  icon: 'pi pi-folder',
  route: '/mi-feature', // O '/inventario/mi-feature' si el dominio usa prefijo
  permission: Permissions.MI_PERMISO_CONSULTAR,
}
```

### Paso 9: Pruebas Unitarias (Specs)
Crea `{feature}.spec.ts`:
- Emite un mock de `AuthService` configurando los permisos deseados.
- Verifica que sin permisos las acciones protegidas no se renderizan, y con permisos se visualizan correctamente.
- Agrega la aserción de ruta en `src/app/routes.spec.ts`.

---

### 9.1 Cómo Reemplazar un Placeholder Existente
Cuando un caso de uso sustituya una ruta que hoy apunta a `PlaceholderFeature` (por ejemplo `/mps`, `/proveedores`, etc.):
1. **Remover el Placeholder de `app.routes.ts`:** Elimina el bloque correspondiente en la sección de placeholders de `app.routes.ts` (ej. el bloque `{ path: 'mps', canActivate: [roleGuard], loadComponent: ... }`).
2. **Crear la Feature en su Dominio:** Desarrolla la estructura completa en `features/{dominio}/{feature}/` con su `{feature}.routes.ts`.
3. **Registrar en `{dominio}.routes.ts`:** Agrega la ruta en el archivo de rutas del dominio con `path: 'mps'` (o el nombre correspondiente).
4. **Validación:** El ítem del sidebar ya apuntará a `/mps`, por lo que el enrutador cargará de inmediato la nueva implementación real.

---

### 9.2 Cómo Crear un Dominio Nuevo
Cuando se requiera crear un dominio de negocio completamente nuevo (por ejemplo, `compras` o `produccion`):
1. **Crear la Carpeta del Dominio:** `src/app/features/{nuevo-dominio}/`.
2. **Crear el Archivo de Rutas del Dominio:** `src/app/features/{nuevo-dominio}/{nuevo-dominio}.routes.ts` exportando `const NUEVO_DOMINIO_ROUTES: Routes = [...]`.
3. **Registrar en `app.routes.ts`:** En el array `children` del layout principal:
   ```typescript
   {
     path: '', // o 'nuevo-dominio' si requiere prefijo explícito en todas sus URLs
     loadChildren: () =>
       import('./features/{nuevo-dominio}/{nuevo-dominio}.routes').then(
         (m) => m.NUEVO_DOMINIO_ROUTES,
       ),
   },
   ```
4. **Configurar la Zona de Aislamiento en ESLint (`eslint.config.js`):**  
   Bajo la regla `import-x/no-restricted-paths`, agregar el nuevo objeto de zona para impedir que otros dominios importen de él y viceversa:
   ```javascript
   {
     target: './src/app/features/{nuevo-dominio}',
     from: './src/app/features',
     except: ['./{nuevo-dominio}'],
     message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
   },
   ```

---

## 10. Deuda Técnica Conocida y Observaciones

1. **Dashboard atado al primer almacén activo:**  
   - *Ubicación:* Función `loadMovimientos()` en `features/dashboard/pages/dashboard.ts`.
   - *Detalle:* Los movimientos recientes del dashboard se consultan forzando el ID del primer almacén devuelto (`almacenes.find((a) => a.activo) ?? almacenes[0]`). Si hay múltiples almacenes, el usuario no visualiza actividad global.
2. **Fallback a `saldos[0]` en diálogos de stock:**  
   - *Ubicación:* Función `consultarSaldo()` en `features/inventario/saldos/components/movimiento-form-dialog.ts` y función `consultarStockActual()` en `features/inventario/saldos/components/kardex-dialog.ts`.
   - *Detalle:* Si la búsqueda del saldo específico falla o no coincide, el código recurre a `|| saldos[0]`, lo cual puede atribuir erróneamente cantidades disponibles o reservadas de un artículo/almacén distinto.
3. **Duplicación de endpoints y servicios:**  
   - *Ubicación:* Métodos `getAlmacenes()`, `getUbicaciones()` y `getArticulos()` en `saldos-inventario.service.ts` reimplementan llamadas existentes en otros servicios.
   - *Ubicación:* Métodos `getExplosion()` y `getImplosion()` en `articulos.service.ts` duplican los mismos métodos fuertemente tipados de `bom.service.ts`.
4. **Uso de `window.confirm` en `ModalBase`:**  
   - *Ubicación:* Función `handleClose()` en `shared/components/modal-base/modal-base.ts`.
   - *Detalle:* Valida cambios sin guardar con el diálogo nativo sincrónico del navegador en lugar de un servicio UI accesible de confirmación (`ConfirmationService`).
5. **Directivas estructurales de autorización sin uso en producción:**  
   - *Ubicación:* `HasRoleDirective` (`has-role.directive.ts`) no tiene usos en toda la aplicación. `HasPermissionDirective` (`has-permission.directive.ts`) solo se usa en un spec unitario. El proyecto ha adoptado el patrón reactivo con `@if (canAction())` basado en signals en los componentes.
6. **Logging en consola en código de producción:**  
   - *Ubicación:* Callbacks `error:` de subscripciones en componentes y stores presentan llamadas a `console.error` o `console.warn` en lugar de notificaciones visuales al usuario (Toast de PrimeNG) o un interceptor centralizado de errores.
7. **Budget de Bundle Inicial Excedido:**  
   - *Detalle:* El tamaño total del bundle inicial asciende a **832.85 kB** frente al presupuesto configurado de advertencia de **500.00 kB** en `angular.json` (superado por 332.85 kB).
