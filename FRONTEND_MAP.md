# Mapa de Arquitectura Frontend - Nexo MRP

> **Documento de Referencia Técnica para el Equipo (Sprint 2)**  
> **Ubicación:** `nexo-mrp/frontend` | **Framework:** Angular 22 | **Estilos:** Tailwind CSS v4 + PrimeNG v22

---

## 1. Arquitectura Actual

### 1.1 Versión y Tipo de Componentes
- **Versión de Angular:** **22.1.6** (`@angular/core: ^22.1.6`, Node `>=22`).
- **Paradigmas de componentes:** **100% Standalone Components**. No existe ningún `NgModule` (`@NgModule`) en el proyecto.
- **Detección de cambios:** Predominantemente `ChangeDetectionStrategy.OnPush` en componentes de layout y páginas principales.
- **Inyección de dependencias:** Inyección funcional moderna con `inject(Service)` en lugar de inyección por constructor.

### 1.2 Patrón de Arquitectura
El proyecto sigue una estructura **modular híbrida orientada a features/dominio con capas de soporte**:
```
src/app/
├── core/       # Infraestructura global singleton (Auth, Guards, Interceptors, Theme)
├── layout/     # Envoltura estructural (Header, Sidebar colapsable con RBAC, MainLayout)
├── shared/     # Elementos reutilizables transversales (Directivas, Modales, Modelos genéricos)
└── features/   # Módulos funcionales de negocio (articulos, almacenes, inventario, etc.)
```
- **Nivel de respeto del patrón:** **Medio-Alto**.
  - **Bien respetado:** Separación de `core/` y `layout/`. Los guards y el interceptor controlan el flujo de sesión global.
  - **Inconsistencias:** Existen importaciones cruzadas entre features (ejemplo: `articulos` importa de `unidades-medida`; `almacenes` e `inventario` importan de `ubicaciones` y `movimientos`). Parte de los modelos están en `shared/models/` y otra parte en carpetas internas de cada feature.

### 1.3 Manejo de Capas Clave

| Capa | Implementación Real en el Proyecto |
| :--- | :--- |
| **Rutas y Lazy Loading** | Centralizadas en `app.routes.ts`. Se cargan componentes de forma diferida mediante `loadComponent: () => import(...)`. |
| **Gestión de Estado** | Reactiva con **Angular Signals** (`signal`, `computed`, `update`). Las features más maduras usan **Store Services** (`@Injectable({ providedIn: 'root' })`) como `ArticulosStore`, `AlmacenesStore`, `SaldosInventarioStore` y `CalendarioStore`. |
| **Servicios HTTP** | Inyectables en root (`providedIn: 'root'`) que consumen `HttpClient` vía `inject()` y devuelven `Observable<T>`. |
| **Interceptors** | Funcionales (`HttpInterceptorFn`). `authInterceptor` en `core/interceptors/auth.interceptor.ts` inyecta automáticamente el token JWT Bearer y captura errores 401 para redireccionar a `/login`. |
| **Guards** | Funcionales (`CanActivateFn`):<br>• `authGuard`: Valida token y sesión activa en `AuthService`.<br>• `roleGuard`: Valida rol contra `route.data['roles']`.<br>• `permissionGuard`: Valida permisos granulares (claim `permisos` del JWT o rol `ADMINISTRADOR`) contra `route.data['permission']`. |
| **Modelos / Tipos** | Interfaces TypeScript tipadas estrictamente. Se ubican entre `src/app/shared/models/` y `src/app/features/{feature}/models/`. |
| **Estilos y UI** | **Tailwind CSS v4** (`@theme` con variables de diseño en `styles.scss`) complementado con **PrimeNG v22** mediante preset personalizado `NexoPreset` (`core/theme/nexo-preset.ts`) basado en Aura. Iconografía con PrimeIcons (`primeicons`). |

---

## 2. Árbol de Carpetas Comentado

### 2.1 Estructura General de `src/app`
```text
src/app/
├── app.config.ts                     # Configuración global de la aplicación (providers, HTTP, Router, PrimeNG)
├── app.routes.ts                     # Definición central de rutas y protección por Guards
├── app.ts / app.html                 # Componente raíz de la aplicación (<router-outlet>)
├── core/                             # Servicios singleton y configuración de infraestructura
│   ├── auth/                         # Autenticación, sesión en sessionStorage, decodificación JWT
│   ├── guards/                       # Guards funcionales de navegación (auth, role, permission)
│   ├── interceptors/                 # Interceptores HTTP (inyección de Bearer y captura de 401)
│   ├── permissions/                  # Definición y normalización de roles (AppRole)
│   └── theme/                        # Preset semántico de diseño PrimeNG (NexoPreset)
├── layout/                           # Componentes de envoltorio visual
│   ├── header/                       # Barra superior (perfil rápido, notificaciones, toggles)
│   ├── layout.service.ts             # Estado reactivo del sidebar (colapsado, drawer móvil)
│   ├── main-layout/                  # Shell contenedor que integra Sidebar + Header + RouterOutlet
│   └── sidebar/                      # Menú lateral colapsable con filtrado dinámico por roles (*appHasRole)
├── shared/                           # Utilidades y componentes transversales
│   ├── components/
│   │   ├── modal-base/               # Componente base accesible para ventanas modales (ModalBase)
│   │   └── placeholder/              # Pantalla provisional para módulos en construcción (PlaceholderFeature)
│   ├── directives/                   # Directivas estructurales RBAC (*appHasRole, *appHasPermission)
│   ├── models/                       # Modelos transversales (artículos, almacenes, movimientos, stock, usuarios)
│   └── utils/                        # Funciones utilitarias (generador de iniciales de usuario)
└── features/                         # Módulos de dominio de negocio
```

### 2.2 Diagnóstico de Features Existentes

| Feature (`src/app/features/`) | Estado | Archivos / Componentes Clave | Descripción |
| :--- | :---: | :--- | :--- |
| **`articulos`** | **COMPLETO** | `pages/articulos.*`, `articulos.store.ts`, `articulos.service.ts`, subcomponentes de diálogos | Catálogo maestro de artículos. Filtros por búsqueda, tipo, clase ABC y estado. Modal de recálculo ABC y tabs de detalle con explosión de materiales y parámetros. **Feature modelo del proyecto.** |
| **`almacenes`** | **COMPLETO** | `pages/almacenes.*`, `almacenes.store.ts`, `almacenes.service.ts`, subcomponentes de tabla y modales | Mantenimiento de almacenes (crear, editar, borrado lógico, reactivar) y modal integrado para administrar ubicaciones internas. |
| **`auth`** | **COMPLETO** | `pages/login.*`, `core/auth/auth.service.ts` | Formulario reactivo de login, persistencia en sesión, recordatorio de credenciales y redirecciones. |
| **`bom`** | **COMPLETO** | `pages/bom.*`, `bom.service.ts`, `bom.model.ts` | Listas de materiales (BOM). Árbol jerárquico de explosión e implosión con PrimeNG TreeTable y modal de creación/edición. Componente monolítico. |
| **`calendario-fabrica`** | **COMPLETO** | `pages/calendario-fabrica.*`, `calendario.store.ts`, `calendario-grid/`, `calendario-lista/` | Calendario operativo de planta. Vista mensual en cuadrícula, vista lista, gestión de feriados y días no laborables. Bien modularizado. |
| **`dashboard`** | **COMPLETO** | `pages/dashboard.*`, `kpi-card/`, `movimientos-chart/`, `roles-chart/` | Tablero principal multi-rol. Muestra métricas clave de inventario, movimientos y usuarios con fallback de errores por bloque. |
| **`inventario`** | **COMPLETO** | `pages/saldos-inventario.*`, `saldos-inventario.store.ts`, `movimiento-form-dialog.ts`, `kardex-dialog.ts` | Consulta de saldos por artículo y almacén. Diálogos emergentes para registrar movimientos manuales y consultar historial Kardex. |
| **`parametros`** | **COMPLETO** | `pages/parametros.*`, `configuracion.service.ts`, sub-cards de configuración | Configuración de parámetros globales del sistema, capacidad de producción y turnos. |
| **`perfil`** | **COMPLETO** | `pages/profile.*` | Vista de consulta del perfil del usuario en sesión, roles asignados e iniciales. |
| **`usuarios`** | **COMPLETO** | `pages/users.*`, `pages/roles-permisos.*`, `usuarios.service.ts`, `roles.service.ts` | Módulo administrador: gestión de usuarios, creación de roles y matriz de permisos granulares. |
| **`unidades-medida`** | **COMPLETO (Headless)** | `services/unidades-medida.service.ts`, `models/unidad-medida.model.ts` | Sin página propia. Servicio y modelos consumidos por el modal de unidades de medida dentro del catálogo de artículos. |
| **`movimientos`** | **A MEDIAS / OBSOLETO** | `pages/movimientos.*`, `pages/kardex.*`, `services/movimientos.service.ts` | Las páginas individuales están comentadas en rutas. Solo su servicio (`MovimientosService`) sigue activo para alimentar el modal de inventario y el dashboard. |
| **`ubicaciones`** | **A MEDIAS / OBSOLETO** | `pages/ubicaciones.*`, `services/ubicaciones.service.ts` | La página individual está comentada en rutas. Su servicio (`UbicacionesService`) sigue activo para alimentar el modal embebido dentro de Almacenes. |
| **`planificacion`** | **OBSOLETO** | `pages/planificacion.*` | Página independiente comentada en rutas. Su funcionalidad fue consolidada dentro de la pestaña "Parámetros" del modal de detalle de artículos. |
| **`mps`, `proveedores`, `solicitudes-compra`, `ordenes-compra`, `pedidos-clientes`, `atp`, `ordenes-produccion`, `registrar-consumo`, `reportes`** | **VACÍOS / PLACEHOLDERS** | Usan `PlaceholderFeature` (`shared/components/placeholder/placeholder.ts`) | Rutas declaradas y protegidas por roles en `app.routes.ts`, preparadas con la directiva RBAC listas para iniciar su desarrollo funcional en los siguientes sprints. |

---

## 3. Mapa de Navegación

### 3.1 Tabla de Rutas y Endpoints del Backend

| Ruta | Componente / Página | Feature | Servicio(s) Consumido(s) | Endpoint(s) Backend | Guard(s) y Permisos |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `/login` | `Login` | `auth` | `AuthService` | `POST /api/auth/login` | *Pública (sin guard)* |
| `/` | *(Redirección a `/dashboard`)* | — | — | — | `authGuard` |
| `/dashboard` | `Dashboard` | `dashboard` | `SaldosService`<br>`MovimientosService`<br>`UsuariosService` | `GET /api/saldos`<br>`GET /api/movimientos`<br>`GET /api/users` | `authGuard`<br>`roleGuard` (`ALL_ROLES`) |
| `/perfil`<br>*(alias `/profile`)* | `ProfileComponent` | `perfil` | `AuthService` | *(Lectura reactiva local de `currentUser()`)* | `authGuard`<br>`roleGuard` (`ALL_ROLES`) |
| `/users` | `Users` | `usuarios` | `UsuariosService`<br>`RolesService` | `GET /api/users`<br>`POST /api/users`<br>`PUT /api/users/{id}`<br>`PUT /api/users/{id}/roles`<br>`DELETE /api/users/{id}`<br>`GET /api/roles` | `authGuard`<br>`roleGuard` (`ADMINISTRADOR`) |
| `/roles-permisos` | `RolesPermisos` | `usuarios` | `RolesService` | `GET /api/roles`<br>`POST /api/roles`<br>`PUT /api/roles/{id}`<br>`GET /api/roles/permisos` | `authGuard`<br>`roleGuard` (`ADMINISTRADOR`) |
| `/parametros` | `Parametros` | `parametros` | `ConfiguracionService` | `GET /api/configuracion`<br>`PUT /api/configuracion` | `authGuard`<br>`roleGuard` (`ADMINISTRADOR`) |
| `/calendario`<br>*(alias `/calendario-fabrica`)* | `CalendarioFabrica` | `calendario-fabrica` | `CalendarioFabricaService` | `GET /api/configuracion/calendario`<br>`POST /api/configuracion/calendario`<br>`PUT /api/configuracion/calendario/{id}`<br>`DELETE /api/configuracion/calendario/{id}` | `authGuard`<br>`permissionGuard` (`PARAMETROS_SISTEMA_CONSULTAR`) |
| `/articulos`<br>*(alias `/productos/articulos`)* | `ArticulosPage` | `articulos` | `ArticulosService`<br>`UnidadesMedidaService` | `GET /api/articulos`<br>`POST /api/articulos`<br>`PUT /api/articulos/{id}`<br>`DELETE /api/articulos/{id}`<br>`POST /api/articulos/calcular-abc`<br>`PUT /api/articulos/{id}/clase-abc`<br>`GET /api/articulos/{id}/parametros-planificacion`<br>`PUT /api/articulos/{id}/parametros-planificacion`<br>`GET /api/articulos/{id}/explosion`<br>`GET /api/articulos/{id}/implosion`<br>`GET /api/unidades-medida`<br>`POST /api/unidades-medida` | `authGuard`<br>`permissionGuard` (`ARTICULOS_CONSULTAR`) |
| `/bom` | `Bom` | `bom` | `BomService`<br>`ArticulosService` | `GET /api/boms`<br>`POST /api/boms`<br>`PUT /api/boms/{id}`<br>`DELETE /api/boms/{id}`<br>`GET /api/articulos`<br>`GET /api/articulos/{id}/explosion`<br>`GET /api/articulos/{id}/implosion` | `authGuard`<br>`roleGuard` (`PLANIFICADOR`) |
| `/inventario/almacenes`<br>*(alias `/almacenes`)* | `AlmacenesPage` | `almacenes` | `AlmacenesService`<br>`UbicacionesService` | `GET /api/almacenes`<br>`POST /api/almacenes`<br>`PUT /api/almacenes/{id}`<br>`DELETE /api/almacenes/{id}`<br>`GET /api/almacenes/{id}/ubicaciones`<br>`POST /api/almacenes/{id}/ubicaciones`<br>`PUT /api/almacenes/{id}/ubicaciones/{uid}`<br>`DELETE /api/almacenes/{id}/ubicaciones/{uid}` | `authGuard`<br>`permissionGuard` (`ALMACENES_CONSULTAR`) |
| `/inventario/saldos`<br>*(alias `/inventario`, `/saldos`)* | `SaldosInventarioPage` | `inventario` | `SaldosInventarioService`<br>`MovimientosService` | `GET /api/saldos`<br>`GET /api/almacenes`<br>`GET /api/articulos`<br>`GET /api/almacenes/{id}/ubicaciones`<br>`GET /api/movimientos`<br>`POST /api/movimientos` | `authGuard`<br>`permissionGuard` (`INVENTARIO_CONSULTAR`) |
| `/mps` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`PLANIFICADOR`, `JEFE_PRODUCCION`) |
| `/proveedores` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`COMPRADOR`) |
| `/solicitudes-compra` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`COMPRADOR`) |
| `/ordenes-compra` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`COMPRADOR`) |
| `/pedidos-clientes` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`JEFE_PRODUCCION`) |
| `/atp` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`JEFE_PRODUCCION`) |
| `/ordenes-produccion` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`JEFE_PRODUCCION`, `OPERADOR_DE_PLANTA`) |
| `/registrar-consumo` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`OPERADOR_DE_PLANTA`) |
| `/reportes` | `PlaceholderFeature` | `shared` | *(Ninguno)* | *(Sin endpoint)* | `authGuard`<br>`roleGuard` (`ADMINISTRADOR`, `PLANIFICADOR`, `COMPRADOR`, `JEFE_PRODUCCION`) |

---

## 4. Reglas para Seguir (Convenciones Reales del Proyecto)

### 4.1 Nomenclatura de Archivos y Clases
- **Archivos:** `kebab-case` con sufijo del tipo de elemento:
  - Páginas: `mi-feature.ts` y `mi-feature.html`
  - Componentes/Diálogos: `mi-elemento-dialog.ts` o `mi-tabla.ts`
  - Servicios: `mi-feature.service.ts`
  - Stores: `mi-feature.store.ts`
  - Modelos: `mi-feature.model.ts`
  - Tests: `mi-feature.spec.ts`
- **Clases TypeScript:** `PascalCase`:
  - Páginas: `MiFeaturePage` (ej. `ArticulosPage`, `AlmacenesPage`) o sustantivo directo (`Users`, `Parametros`).
  - Servicios: `MiFeatureService` (ej. `ArticulosService`).
  - Stores: `MiFeatureStore` (ej. `ArticulosStore`).

### 4.2 Dónde Ubicar Cada Archivo
| ¿Qué quieres agregar? | ¿Dónde se ubica? | Ejemplo |
| :--- | :--- | :--- |
| **Nueva página / vista** | `src/app/features/{nombre-feature}/pages/` | `src/app/features/ordenes-compra/pages/ordenes-compra.ts` |
| **Diálogo / subcomponente de feature** | `src/app/features/{nombre-feature}/components/` | `src/app/features/ordenes-compra/components/orden-compra-dialog.ts` |
| **Componente compartido en toda la app** | `src/app/shared/components/{nombre}/` | `src/app/shared/components/confirm-action-modal/` |
| **Servicio de comunicación HTTP** | `src/app/features/{nombre-feature}/services/` | `src/app/features/ordenes-compra/services/ordenes-compra.service.ts` |
| **Estado reactivo de la pantalla (Store)**| `src/app/features/{nombre-feature}/services/` | `src/app/features/ordenes-compra/services/ordenes-compra.store.ts` |
| **Modelos/DTOs del módulo** | `src/app/features/{nombre-feature}/models/` | `src/app/features/ordenes-compra/models/orden-compra.model.ts` |
| **Modelo reutilizado por > 2 dominios** | `src/app/shared/models/` | `src/app/shared/models/proveedor.model.ts` |
| **Registro de la ruta** | `src/app/app.routes.ts` | Bloque hijo de `MainLayout` con `canActivate` |
| **Enlace en el menú lateral** | `src/app/layout/sidebar/sidebar.html` | Con directiva `*appHasRole` o `*appHasPermission` |

### 4.3 Conexión de un Servicio con el Backend
1. **Configuración de base:** El archivo `src/environments/environment.ts` declara `apiUrl: ''`. En desarrollo, Angular CLI utiliza el archivo `proxy.conf.json` para redirigir peticiones `/api/*` a `http://localhost:8080`:
   ```json
   {
     "/api": {
       "target": "http://localhost:8080",
       "secure": false,
       "changeOrigin": true
     }
   }
   ```
2. **Estructura estándar de un Servicio:**
   ```typescript
   import { HttpClient } from '@angular/common/http';
   import { inject, Injectable } from '@angular/core';
   import { Observable } from 'rxjs';
   import { environment } from '../../../../environments/environment';
   import { MiModeloResponse, CreateMiModeloRequest } from '../models/mi-modelo.model';

   @Injectable({ providedIn: 'root' })
   export class MiFeatureService {
     private readonly http = inject(HttpClient);
     private readonly baseUrl = `${environment.apiUrl}/api/mi-recurso`;

     getAll(): Observable<MiModeloResponse[]> {
       return this.http.get<MiModeloResponse[]>(this.baseUrl);
     }

     create(payload: CreateMiModeloRequest): Observable<MiModeloResponse> {
       return this.http.post<MiModeloResponse>(this.baseUrl, payload);
     }
   }
   ```
3. **Autenticación en peticiones:** No agregues headers de autorización manuales. El interceptor `authInterceptor` (`core/interceptors/auth.interceptor.ts`) inyecta automáticamente el token JWT presente en `sessionStorage`.

### 4.4 Componentes Compartidos Reutilizables Existentes
No los vuelvas a crear; utiliza los que ya están disponibles:
- **`ModalBase` (`app-modal-base`)** (`src/app/shared/components/modal-base/modal-base.ts`):
  Modal genérico accesible con gestión de Escape, Focus Trap por teclado, backdrop y slots semánticos:
  ```html
  <app-modal-base [isOpen]="isOpen()" [title]="'Nuevo Registro'" (close)="onClose()">
    <div modal-header><h3 class="font-bold text-lg">Título</h3></div>
    <div modal-body><!-- Inputs / Contenido --></div>
    <div modal-footer><!-- Botones Cancelar / Guardar --></div>
  </app-modal-base>
  ```
- **Directivas RBAC:**
  - `*appHasRole="['ADMINISTRADOR', 'COMPRADOR']"` (`src/app/shared/directives/has-role.directive.ts`)
  - `*appHasPermission="'ARTICULOS_CREAR'"` (`src/app/shared/directives/has-permission.directive.ts`)
- **Utilidades:**
  - `getInitials(fullName)` (`src/app/shared/utils/initials.helper.ts`): Para avatares con iniciales.

---

## 5. Problemas y Deuda Técnica

### Prioridad Alta (Impacto Directo en Mantenibilidad y Bugs)
1. **Código muerto y rutas huérfanas en producción:**
   - `src/app/features/movimientos/pages/` (`movimientos.ts`, `kardex.ts`): Sus rutas fueron comentadas en `app.routes.ts` porque la lógica se integró en `inventario`. Los archivos siguen existiendo y pueden confundir al equipo.
   - `src/app/features/ubicaciones/pages/` (`ubicaciones.ts`): Su ruta fue comentada porque se consolidó en el modal de almacenes.
   - `src/app/features/planificacion/pages/` (`planificacion.ts`): Su ruta fue comentada porque se consolidó dentro del modal de detalle de artículos.
2. **Servicio deprecado aún en consumo activo:**
   - `SaldosService` (`src/app/features/inventario/services/saldos.service.ts`) tiene la anotación `@deprecated Use SaldosInventarioService instead`, pero sigue siendo importado e inyectado por `dashboard.ts` y `movimientos.service.ts`.
3. **Uso de primitivas del navegador (`alert()`) en lugar de UI:**
   - En `features/planificacion/pages/planificacion.ts` (líneas 119 y 140) se utiliza `alert(...)` de JavaScript nativo en lugar de `MessageService` / `Toast` de PrimeNG.

### Prioridad Media (Inconsistencias de Arquitectura)
1. **Componente monolítico en `bom.ts`:**
   - `src/app/features/bom/pages/bom.ts` tiene más de 790 líneas de código que mezclan lógica de árbol de datos, llamadas HTTP directas, validaciones de formularios y estado, en lugar de separar la gestión en un Store con Signals y subcomponentes (`bom-tree`, `bom-form-dialog`).
2. **Rutas duplicadas y archivo de rutas no utilizado:**
   - En `app.routes.ts` existen rutas duplicadas apuntando al mismo componente: `/articulos` y `/productos/articulos`; `/calendario` y `/calendario-fabrica`.
   - El archivo `src/app/features/calendario-fabrica/calendario-fabrica.routes.ts` define `CALENDARIO_FABRICA_ROUTES` pero no es utilizado por `app.routes.ts` (que importa el componente directamente).
3. **Dispersión de modelos y dependencias cruzadas entre features:**
   - Modelos como `UnidadMedidaResponse` y `UbicacionResponse` están en carpetas de sus respectivas features pero son requeridos por `articulos` e `inventario`. Deberían promoverse a `shared/models/` para evitar acoplamiento cruzado de carpetas entre features.

### Prioridad Baja (Limpieza y Consistencia de Estilo)
1. **Archivos HTML residuales sin contenido:**
   - `src/app/features/inventario/pages/saldos.html` contiene únicamente `<!-- Deprecated: Contenido migrado a saldos-inventario.html -->`.
   - `src/app/features/inventario/pages/saldos.ts` es únicamente un re-export de `SaldosInventarioPage`.
2. **Disparidad en nombres de componentes:**
   - Algunos componentes usan sufijo `Page` (`ArticulosPage`, `AlmacenesPage`), otros `Component` (`ProfileComponent`), y otros nombres planos (`Users`, `Bom`, `Parametros`). Conviene estandarizar a `{Nombre}Page`.

---

## 6. Guía Rápida para el Equipo (Sprint 2)

### 6.1 Checklist: Antes de Crear una Pantalla Nueva
- [ ] **1. Modelo:** Crear `src/app/features/{modulo}/models/{modulo}.model.ts` con interfaces para Requests, Responses y Enums.
- [ ] **2. Servicio HTTP:** Crear `src/app/features/{modulo}/services/{modulo}.service.ts` usando `baseUrl = `${environment.apiUrl}/api/{recurso}``.
- [ ] **3. Store con Signals:** Crear `src/app/features/{modulo}/services/{modulo}.store.ts` para manejar la lista, carga (`loading`), errores (`error`), filtros y paginación en memoria.
- [ ] **4. Componente de Página:** Crear `src/app/features/{modulo}/pages/{modulo}.ts` y `.html` (`standalone: true`, `ChangeDetectionStrategy.OnPush`).
- [ ] **5. Diálogos / Tablas:** Si hay formularios o tablas complejas, extraer a `components/{modulo}-form-dialog.ts` usando `app-modal-base`.
- [ ] **6. Registrar Ruta:** Reemplazar el `PlaceholderFeature` en `src/app/app.routes.ts` por la nueva página con lazy loading y su `roleGuard` o `permissionGuard`.
- [ ] **7. Verificar Menú:** Comprobar que en `src/app/layout/sidebar/sidebar.html` el enlace tenga la ruta correcta y su `*appHasRole`.

---

### 6.2 Flujo de Referencia Completo: Feature `articulos`
La feature **Artículos** es la mejor implementada del repositorio. Su arquitectura sigue este flujo limpio:

```mermaid
graph TD
    A["Ruta en app.routes.ts (/articulos)"] --> B["ArticulosPage (pages/articulos.ts)"]
    B --> C["ArticulosTabla (components/articulos-tabla.ts)"]
    B --> D["ArticuloFormDialog (components/articulo-form-dialog.ts)"]
    B --> E["ArticulosStore (services/articulos.store.ts)"]
    E --> F["ArticulosService (services/articulos.service.ts)"]
    F --> G["shared/models/articulo.models.ts"]
    F --> H["Backend: /api/articulos"]
```

1. **Ruta (`app.routes.ts`):**
   ```typescript
   {
     path: 'articulos',
     canActivate: [permissionGuard],
     data: { permission: 'ARTICULOS_CONSULTAR' },
     loadComponent: () =>
       import('./features/articulos/pages/articulos').then((m) => m.ArticulosPage),
   }
   ```
2. **Página (`pages/articulos.ts`):**
   Inyecta el Store (`store = inject(ArticulosStore)`), inicializa la carga (`store.cargar()`) y delega la visualización a componentes hijos.
3. **Componente hijo (`components/articulos-tabla.ts`):**
   Recibe listas o consume el store, emite eventos con `@Output()` o `output()` para editar, ver detalle o desactivar.
4. **Store reactivo (`services/articulos.store.ts`):**
   Maneja signals: `articulos = signal<ArticuloResponse[]>([])`, `filtrados = computed(...)`, `loading = signal(false)`.
5. **Servicio HTTP (`services/articulos.service.ts`):**
   Llama a `this.http.get<ArticuloResponse[]>(`${this.baseUrl}`, { params })`.
6. **Modelo (`shared/models/articulo.models.ts`):**
   Define el contrato `ArticuloResponse`, `CreateArticuloRequest`, `ClasificacionAbc`, etc.
