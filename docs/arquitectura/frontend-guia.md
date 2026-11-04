# Guía de arquitectura y patrones del frontend (NexoMRP)

> Guía de referencia para **cualquier desarrollo en `frontend/`**. El objetivo es que todo lo
> nuevo se vea, se estructure y se pruebe igual que lo existente. Si algo de este documento
> contradice al código, **manda el código**: actualiza este archivo en el mismo commit.
>
> Estado verificado: Angular 22 + PrimeNG 22 + Tailwind 4 sobre Vitest. `npm test` (122 pruebas) y
> `npm run build` en verde.
>
> Contenido: §1–§21 son los **patrones vigentes** (obligatorios). §22 es el **plan de
> implementación del frontend del Sprint 2** (HU-16, 17, 18, 23 y 25) y se ejecuta respetando
> estrictamente lo anterior.

---

## 1. Stack y versiones

| Pieza | Versión / herramienta | Notas |
|---|---|---|
| Framework | **Angular 22.2** | **Standalone components** (no hay `NgModule`), signals y control flow `@if/@for`. Pide Node ≥ 24.15 (`scripts/ensure-node.ps1` baja el 24.21 a `.tools/` si el del equipo es más viejo) |
| Lenguaje | **TypeScript 6.0**, `strict`, `strictTemplates` | `noPropertyAccessFromIndexSignature` activo. Angular 22 no admite TypeScript 7 |
| UI | **PrimeNG 22.1** + `@primeuix/themes` (preset Aura) | Tema propio en `core/theme/nexo-preset.ts` |
| CSS | **Tailwind 4** (`@use "tailwindcss"` + `@theme`) | Tokens propios en `src/styles.scss` |
| Iconos | **PrimeIcons** (`pi pi-*`) | No se usan fuentes de iconos externas |
| Tipografía | **Open Sans** (`@fontsource/open-sans`) | Se define como fuente por defecto |
| Pruebas | **Vitest 5** vía `@angular/build:unit-test` (jsdom 29) | `describe/it/expect` importados de `vitest` |
| Lint | **ESLint 10 + angular-eslint 22** (`import-x`) | Regla de fronteras entre features |
| Formato | **Prettier** (`printWidth 100`, `singleQuote`) | `.editorconfig`: 2 espacios (4 en Java) |

---

## 2. Comandos y entorno

```bash
cd frontend
cp src/environments/license.example.ts src/environments/license.ts   # OBLIGATORIO
npm ci
npm start        # ng serve + proxy a http://localhost:8080
npm test         # Vitest, una sola pasada (--watch=false)
npm run build    # build de producción
npm run lint     # ESLint (features, core, shared, templates)
```

- **`src/environments/license.ts` está ignorado por git** e `app.config.ts` lo importa
  (`PRIMEUI_LICENSE`). Sin él fallan `build` y `test`. Nunca lo subas.
- `proxy.conf.json` redirige `/api` y `/actuator` a `localhost:8080`. En código, la base de las
  llamadas sale de `environment.apiUrl` (`@env/environment`).

---

## 3. Arquitectura de carpetas

```
src/
├── environments/            # environment.ts, license.ts (ignorado), license.example.ts
├── styles.scss              # Tailwind + tokens @theme + overrides globales de PrimeNG
└── app/
    ├── app.ts / app.html    # raíz: <router-outlet/> + <p-toast/> + <p-confirmdialog/>
    ├── app.config.ts        # providers globales (router, http+interceptor, PrimeNG, servicios)
    ├── app.routes.ts        # rutas raíz (login, shell autenticado, placeholders)
    ├── core/                # infraestructura transversal (SIN dependencias de features)
    │   ├── auth/            # AuthService, modelos, SessionResetService
    │   ├── guards/          # authGuard, permissionGuard, roleGuard, superAdminGuard
    │   ├── interceptors/    # authInterceptor (Bearer + 401), reintentoInterceptor (cortes pasajeros)
    │   ├── navegacion/      # qué hacer si no carga el módulo de una pantalla
    │   ├── permissions/     # Permissions (constantes) y AppRole
    │   ├── tenant/          # contexto temporal de auditoría global SUPER_ADMIN
    │   └── theme/           # NexoPreset (tema PrimeNG)
    ├── shared/              # reutilizable por cualquier feature
    │   ├── components/      # modal-base, placeholder
    │   ├── constants/       # ui.constants.ts (tamaños, debounce, highlights)
    │   ├── directives/      # *appHasPermission, *appHasRole
    │   ├── models/          # interfaces de dominio compartidas (articulo, almacen…)
    │   └── utils/           # helpers puros (initials.helper)
    ├── layout/              # shell: main-layout, sidebar (menú), navbar (header)
    └── features/            # un directorio por dominio de negocio
        ├── auth/            # login
        ├── dashboard/       # composición (exento de la regla de fronteras)
        ├── administracion/  # usuarios, roles, parámetros, calendario
        ├── catalogo/        # artículos, BOM
        ├── inventario/      # almacenes, saldos
        ├── mrp/             # ejecución, políticas, órdenes, excepciones
        ├── notificaciones/
        ├── perfil/
        ├── reportes/
        └── saas/            # planes, registro, suscripción y consola global de tenants
```

---

## 4. Fronteras arquitectónicas (obligatorias)

`eslint.config.js` aplica `import-x/no-restricted-paths`:

1. **Una feature no importa de otra feature.** Si algo se comparte, va a `shared/` o `core/`.
   (Única excepción: `dashboard`, que es capa de composición.)
2. **`core/` no importa de `features/`.** Para que un store pueda reaccionar al logout sin
   invertir la dependencia, existe `SessionResetService` (los stores se registran solos).
3. **`shared/` no importa de `features/`.**

Consecuencia práctica: el `Navbar` (layout) **sí** puede importar `NotificacionesStore` porque
`layout/` no está restringido, pero un servicio de `mrp/` no puede usar uno de `catalogo/`; en ese
caso el modelo/contrato va a `shared/models/`.

> ⚠️ Las zonas de `no-restricted-paths` están **enumeradas una por una** (`administracion`,
> `catalogo`, `inventario`, `auth`, `perfil`, `mrp`; `dashboard` exento). Al crear una feature
> nueva hay que **añadir su zona** en `eslint.config.js`, si no, la regla no la protege.

---

## 5. Alias de importación

`tsconfig.json` define tres alias:

| Alias | Apunta a | Uso |
|---|---|---|
| `@core/*` | `src/app/core/*` | guards, auth, permisos, tema |
| `@shared/*` | `src/app/shared/*` | modelos, constantes, componentes y directivas compartidas |
| `@env/*` | `src/environments/*` | `environment`, `license` |

Regla de estilo: **lo propio de la feature se importa relativo** (`../services/x.service`,
`./components/...`); lo transversal, por alias.

---

## 6. Patrón de una feature

Cada dominio es autocontenido y se subdivide por subfeature:

```
features/<dominio>/
├── <dominio>.routes.ts          # agrega las subrutas del dominio (lazy loadChildren)
└── <subfeature>/
    ├── <subfeature>.routes.ts   # rutas de la subfeature (loadComponent + guard + data)
    ├── pages/                   # componente "contenedor" (dueño del estado de la vista)
    │   ├── nombre.ts
    │   ├── nombre.html
    │   └── nombre.spec.ts
    ├── components/              # componentes presentacionales (inputs/outputs)
    │   ├── nombre-tabla.ts
    │   ├── nombre-form-dialog.ts
    │   └── index.ts             # barrel opcional de la carpeta
    ├── services/
    │   ├── nombre.service.ts    # HTTP puro (un método por endpoint)
    │   └── nombre.store.ts      # estado de la feature con signals
    ├── models/
    │   └── nombre.model.ts      # interfaces/tipos + labels/opciones
    └── utils/                   # helpers puros + specs
```

Nombres de archivo en **kebab-case**; clases en **PascalCase**. El sufijo `Page` se usa en las
páginas (`ArticulosPage`, `EjecucionMrpPage`).

---

## 7. Routing y navegación

- `app.routes.ts` monta: `/login` (pública), el **shell** autenticado (`MainLayout` con
  `authGuard`) y, dentro, los dominios con `path: ''` + `loadChildren`.
- **Todo es lazy**: `loadChildren` para dominios y `loadComponent` para páginas. Nada de
  importaciones estáticas de features en las rutas.
- Los **placeholders** (MPS, proveedores, pedidos, ATP, órdenes…) se declaran al final y usan
  `PlaceholderFeature` con `data: { title, description }`. Al implementar una vista real: se crea
  la feature, se quita la entrada placeholder de `app.routes.ts` y se registra el dominio en el
  shell y en el menú lateral.
- **Alias de URL**: p. ej. `/almacenes` y `/almacenes/…` redirigen al path canónico
  (`/inventario/almacenes`). Mantén ese patrón si agregas rutas nuevas.
- Guard de acceso: **`permissionGuard`** con `data: { permission: Permissions.X }` para toda vista
  operativa, porque los roles propios de cada empresa solo traen permisos. `roleGuard` solo para
  administración (`ADMINISTRADOR`) o plataforma (`SUPER_ADMIN`). `/dashboard` y `/perfil` no llevan
  guard de rol: basta la sesión del shell, y `nivelGuard` manda al Super Admin a su consola.
- Si la vista depende del plan, suma `planModuleGuard` con `data: { requiredModule: 'X' }` (como
  `/reportes`: `REPORTES_CONSULTAR` + módulo `REPORTES`).
- Los guards redirigen a `/dashboard` si no hay acceso (y a `/login` si falla el propio dashboard).
- `routes.spec.ts` **verifica ruta → URL → guards → data** de todas las rutas. Si agregas una
  ruta, agrega también su caso ahí o el spec no la cubrirá.

```ts
// features/mrp/mrp.routes.ts
export const MRP_ROUTES: Routes = [
  { path: 'mrp', pathMatch: 'full', redirectTo: 'mrp/ejecucion' },
  {
    path: 'mrp/ejecucion',
    loadChildren: () => import('./ejecucion/ejecucion.routes').then((m) => m.EJECUCION_ROUTES),
  },
];

// ejecucion.routes.ts
export const EJECUCION_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR', 'PLANIFICADOR'] as AppRole[] },
    loadComponent: () => import('./pages/ejecucion-mrp').then((m) => m.EjecucionMrpPage),
  },
];
```

---

## 8. Seguridad y autorización

`AuthService` (`core/auth`) es la **fuente única** de sesión y permisos:

- Estado por signals: `token`, `currentUser`, `isAuthenticated`, `userRoles`, `userPermissions`,
  `isLoadingUser`.
- Los **permisos se leen del claim `permisos` del JWT** (con respaldo en el usuario almacenado).
- `hasPermission(permiso)` y `hasAnyRole(roles)` devuelven siempre `true` para `ADMINISTRADOR`.
- Sesión en **`sessionStorage`** (`nexomrp.accessToken`, `nexomrp.currentUser`).
- `clearSession()` dispara `SessionResetService.resetAll()`.

Niveles de protección (usar los tres cuando corresponda):

| Nivel | Mecanismo | Cuándo |
|---|---|---|
| Ruta | `permissionGuard` / `roleGuard` + `data` | entrada a la vista |
| Elemento | `*appHasPermission="'ARTICULOS_CREAR'"` / `*appHasRole="[...]"` | bloques de UI |
| Botón | `@if (canCrear())` con `computed(() => auth.hasPermission(...))` | acción puntual |

Los permisos se declaran en `core/permissions/permission.constants.ts` (`Permissions.X`) y los
roles en `core/permissions/role.model.ts` (`AppRole`, `ALL_ROLES`, `normalizeRole`). **No escribas
strings sueltos de permisos/roles.**

El menú lateral se filtra en `layout/sidebar/sidebar-menu.config.ts` (`isNavItemVisible`): si un
ítem define `permission` manda el permiso; si define `roles`, el rol; `ADMINISTRADOR` ve todo. Un
grupo se muestra si al menos un ítem es visible. **Usa `permission`** (con el mismo permiso que
exige el backend): un ítem por rol fijo aparece a roles que el servidor rechaza (403) y no aparece
a roles propios que sí tienen el permiso. Un ítem sin `permission` ni `roles` lo ven todos los
usuarios de empresa (así está el Tablero).

---

## 9. Capa HTTP (services)

Un servicio por recurso, `providedIn: 'root'`, un método por endpoint, tipado y con la URL base
en `environment.apiUrl`:

```ts
@Injectable({ providedIn: 'root' })
export class ArticulosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/articulos`;

  getArticulos(filtros?: ArticuloFiltros): Observable<ArticuloResponse[]> {
    let params = new HttpParams();
    if (filtros?.q?.trim()) params = params.set('q', filtros.q.trim());
    if (filtros?.tipo) params = params.set('tipo', filtros.tipo);
    return this.http.get<ArticuloResponse[]>(this.baseUrl, { params });
  }

  createArticulo(request: CreateArticuloRequest): Observable<ArticuloResponse> {
    return this.http.post<ArticuloResponse>(this.baseUrl, request);
  }
}
```

Reglas:
- **Nunca** armar URLs ni concatenar query strings a mano: `HttpParams` solo con valores definidos.
- Los **modelos** (requests/responses) viven en `models/` de la feature o en `shared/models/` si
  los comparten dominios. Nada de `any` en contratos nuevos.
- La **composición** (cargar, filtrar, paginar, mostrar errores) es del **store/página**, no del
  servicio.
- `authInterceptor` agrega `Authorization: Bearer` y, ante **401**, hace logout y navega a
  `/login` (salvo en el login mismo). No dupliques esa lógica.
- `reintentoInterceptor` repite dos veces las consultas (`GET`) que reciben 429 o 503: Cloud Run los responde unos
  segundos cuando releva una instancia. Lo que cambia datos no se repite. Si una pantalla necesita saberlo al instante,
  no uses 429 ni 503 para un error de negocio.
- Si no carga el módulo de una pantalla (corte pasajero, o versión nueva desplegada con la pestaña abierta),
  `recargarSiNoCargoElModulo` abre esa dirección desde cero, a lo sumo una vez por minuto; si vuelve a fallar, lo avisa.
- Errores del backend tienen forma `ApiError`: `{ status, error, message, path, details }`. Los
  componentes usan `err.error?.message ?? err.error?.detail ?? '<mensaje por defecto>'`.

---

## 10. Estado con signals

**No hay NgRx ni BehaviorSubjects de estado de vista.** El patrón es signals + un store por
feature:

- `signal()` para estado mutable, `computed()` para derivados (filtrados, paginados, totales,
  permisos), `effect()` solo para reaccionar a inputs/servicios externos.
- Los filtros y la paginación se resuelven **en cliente** con `computed` (ver `ArticulosStore`).
- El store expone **mutaciones locales** (`agregarXLocal`, `actualizarXLocal`, `cambiarEstadoLocal`)
  para que la UI se actualice sin recargar todo tras un guardado.
- Todo store `providedIn: 'root'` **debe registrarse** en `SessionResetService` en su constructor:

```ts
constructor() {
  this.sessionReset.register(() => this.reset());
}
reset(): void { /* dejar cada signal en su valor inicial */ }
```

- Constantes de UI en `shared/constants/ui.constants.ts` (`DEFAULT_PAGE_SIZE`,
  `SEARCH_DEBOUNCE_MS`, `HIGHLIGHT_DURATION_MS`). No inventes números mágicos.

---

## 11. Composición de componentes

Regla **contenedor + presentacional**:

- **Página (contenedor)**: inyecta store/servicios, mantiene el estado de modales y llama a las
  APIs; pasa datos por `input` y escucha `output`. Ejemplo canónico: `ArticulosPage`.
- **Componentes**: reciben `input()`/`input.required()` y emiten `output()`; **no** llaman a
  `HttpClient` salvo los diálogos de formulario (que sí guardan, ver §15).
- API de signals (`input.required<T>()`, `output<T>()`), no decoradores `@Input/@Output`.
- `changeDetection: ChangeDetectionStrategy.OnPush` **en todo componente**.
- `inject()` en el cuerpo de la clase, no constructor injection.
- Los eventos de fila/tabla se propagan con `output` (`verDetalle`, `editar`, `desactivar`,
  `reactivar`, `sortChange`, `pageChange`, `limpiarFiltros`, `crearNuevo`).

---

## 12. Diseño visual

### Tokens (`src/styles.scss`, `@theme`)

| Token (clase) | Claro / oscuro | Uso |
|---|---|---|
| `--color-brand` (`bg-brand`, `text-brand`, `border-brand`) | color principal de la empresa | acciones, links, activo |
| `--color-brand-strong` (`hover:bg-brand-strong`) | principal oscurecido | hover del primario |
| `--color-brand-soft` (`bg-brand-soft`) | tinte del principal | seleccionado, fondos suaves |
| `--color-app-bg` (`bg-app-bg`) | `#eef2f7` / `#0b1120` | fondo de la app |
| `--color-card` (`bg-card`) | `#ffffff` / `#111a2e` | tarjetas, diálogos |
| `--color-subtle` (`bg-subtle`) | `#f8fafc` / `#162036` | cabeceras de tabla, hover |
| `--color-sidebar` | color del menú de la empresa | sidebar |
| `--color-ink` (`text-ink`) | `#0f172a` / `#e6edf7` | texto principal |
| `--color-muted` (`text-muted`) | `#64748b` / `#94a3b8` | texto secundario |
| `--color-line` (`border-line`, `bg-line`) | `#e2e8f0` / `#23304a` | bordes |
| `--color-success / warning / danger` | `#16a34a / #f59e0b / #dc2626` | estados |
| `--text-meta` (`text-meta`) | 12px, interlineado 16px | rótulos, fechas, ayudas y texto de controles (mínimo legible) |

**No uses colores fijos** (`text-[#0F172A]`, `bg-[#2563EB]`…): no cambian con el color de la
empresa ni con el modo oscuro. Usa los tokens de arriba o las clases de Tailwind (`slate`, `blue`,
`emerald`…), que el modo oscuro ya adapta. Radios: `rounded-lg` (0.375rem) en controles,
`rounded-xl` en tarjetas y `rounded-full` en pills.

**Texto secundario con `text-muted`**, no `text-slate-400`: sobre blanco, slate-400 da 2.6:1 y se
pierde en un proyector; `text-muted` da 4.8:1 en claro y se aclara en oscuro. `text-slate-400` solo
dentro de zonas oscuras a propósito (consola del MRP, asistente de reportes, portada pública). Los
íconos decorativos de estados vacíos pueden ir en `text-slate-300`. No uses opacidad en textos de
color (`text-blue-800/90`): el modo oscuro solo adapta la clase sin opacidad.

### Modo oscuro

- Se activa con `data-theme="dark"` en `<html>` (lo pone `TenantThemeService` según la
  personalización de la empresa). PrimeNG usa el mismo selector (`darkModeSelector` en
  `app.config.ts`) y su esquema oscuro está en `nexo-preset.ts`.
- `core/theme/_tema-oscuro.scss` adapta las clases de Tailwind: los grises y los tintes claros
  (`bg-*-50/100/200`) se reasignan por variable y los textos oscuros de color (`text-*-600…900`) se
  aclaran. Lo oscuro a propósito (`bg-slate-800/900`) conserva su paleta y se eleva sobre la tarjeta.
  `text-brand`, `text-brand-strong` y `text-danger` también se aclaran como texto; `bg-brand` y
  `bg-danger` conservan su tono para que el texto blanco de los botones mantenga el contraste.
- Los tonos que se usan como texto (`slate-500`, `emerald-600`, `amber-600`, `red-500/600`) están oscurecidos en `@theme`
  para llegar al contraste 4.5:1; axe debe dar 0 incumplimientos en claro y oscuro.
- `frontend/nginx.conf` envía una CSP sin `unsafe-inline` en scripts: nada de `<script>` ni `onclick` en línea, y un dominio
  externo nuevo hay que agregarlo allí. Por eso `inlineCritical` está apagado en `angular.json`.
- Un elemento que deba verse igual en ambos modos (por ejemplo, el fondo blanco de un logo) lleva la
  clase `tema-fijo-claro`.

### PrimeNG

- Preset Aura personalizado en `core/theme/nexo-preset.ts`: primario azul, `surface`, `content`,
  `focusRing`, botones `danger`, y tokens de `dialog`, `toast`, `message`, `tag`, `datatable`,
  `treetable`. **Los ajustes de tema van ahí**, no en CSS suelto por componente.
- `styles.scss` solo contiene: tokens `@theme` (y sus valores oscuros), base (`html/body`, Open
  Sans 14px), el caso especial del `<dialog id="modal-detalle-articulo">` y el paginador compacto
  (`.compact-paginator`).
- Tamaños de control de la app: `h-8`/`h-9`; títulos `text-lg sm:text-xl font-bold tracking-tight`.
  Ojo: `html` usa 14px, así que `1rem` = 14px: `h-8` mide 28px, `h-9` 31,5px y `text-sm` 12,25px. Nada
  baja de 12px: `text-xs` y **`text-meta`** están fijados en 12px en `@theme`, y no se usan tamaños
  arbitrarios menores, salvo las miniaturas de la portada y de Personalización. Si necesitas 32px exactos, usa `h-[32px]`/`size-[32px]`. Los
  botones táctiles principales del celular (barra superior) van a 44px con `size-[44px] sm:size-9`.

### Botonera estándar

```html
<!-- primario -->
<button class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-[#2563EB] hover:bg-[#1D4ED8]
               active:scale-98 text-white rounded-lg text-xs font-semibold shadow-xs
               transition-all cursor-pointer">
  <i class="pi pi-plus text-xs"></i><span>Nuevo artículo</span>
</button>

<!-- secundario / neutro -->
<button class="inline-flex items-center gap-1.5 h-8 px-3.5 bg-white hover:bg-slate-50
               border border-[#E2E8F0] text-[#0F172A] rounded-lg text-xs font-semibold shadow-2xs
               transition-all cursor-pointer">…</button>

<!-- icono -->
<button class="inline-flex items-center justify-center w-8 h-8 bg-white hover:bg-slate-50
               border border-[#E2E8F0] text-[#64748B] hover:text-[#0F172A] rounded-lg
               transition-all cursor-pointer">…</button>
```

### Pills de estado

```html
<!-- activo -->
<span class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-meta font-semibold
             bg-emerald-50 text-emerald-700 border border-emerald-200">
  <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span><span>Activo</span>
</span>
<!-- inactivo -->
<span class="… bg-slate-100 text-slate-600 border-slate-200">…</span>
```

---

## 13. Anatomía de una página estándar

Toda página de listado sigue **el mismo esqueleto** (referencias: `articulos.html`,
`ejecucion-mrp.html`):

```html
<div class="min-h-[calc(100vh-64px)] w-full bg-app-bg p-4 sm:p-5 lg:p-6 space-y-4">
  <!-- 1. Cabecera: título + contador + acciones a la derecha -->
  <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3"> … </div>

  <!-- 2. Banner de error con "Reintentar" (solo si hay error) -->
  @if (store.error(); as err) { <div class="… bg-red-50 border border-red-200 …">…</div> }

  <!-- 3. Tarjeta de filtros: buscador (debounce) + selects + limpiar -->
  <div class="bg-white rounded-xl border border-[#E2E8F0] p-3 shadow-xs"> … </div>

  <!-- 4. Tabla + paginador -->
  <app-<feature>-tabla [data]="…" (editar)="…" … />

  <!-- 5. Modales -->
  <app-<feature>-form-dialog [visible]="…" (visibleChange)="…" (guardado)="…" />
</div>
```

- El título lleva un **contador** en pill (`{{ total() }}`) y una línea de descripción
  `text-xs text-[#64748B]`.
- El buscador usa **debounce** con `SEARCH_DEBOUNCE_MS` y `clearTimeout` en `ngOnDestroy`.
- Los filtros se agrupan en una tarjeta blanca con `rounded-xl border border-[#E2E8F0] shadow-xs`.
- El estado vacío es explícito (ícono `pi-*`, mensaje y acciones "Limpiar filtros" / "Nuevo").
- Las páginas con `p-table` añaden `<p-toast position="top-right" />` local; el resto se apoya en
  el `p-toast` global de `app.html`.

---

## 14. Tablas y paginación

Hay **dos** enfoques, ambos válidos; se elige según el caso:

| Enfoque | Cuándo | Ejemplo |
|---|---|---|
| **Tabla nativa + Tailwind** | Control total del diseño y paginación en cliente | `articulos-tabla.ts` |
| **`p-table`** | Orden por columna, paginador y `ng-template` ya resueltos | `ejecucion-mrp.html` |

Reglas comunes:
- El componente de tabla **no** decide el estado: recibe `loading`, `page`, `pageSize`,
  `totalRecords`, `sortField/sortOrder`, flags de permisos; y emite eventos.
- `loading` se pinta con `p-skeleton` (nativo) o con el spinner del `p-table`.
- Paginador compacto: `styleClass="compact-paginator"` (definido en `styles.scss`) o
  `currentPageReportTemplate="Mostrando {first} a {last} de {totalRecords}"`.
- Fila clicable: `(click)` + `(keydown.enter)` + `tabindex="0"`, y `(click)="$event.stopPropagation()"`
  en la celda de acciones.
- Columnas de acciones: botones de icono con `pTooltip` y `aria-label`.
- Montos/cantidades: `font-mono` y `| number:'1.2-2'`; IDs con `#{{ id }}`.

**Que la tabla quepa a 1280 px.** Con el menú abierto quedan unos 940 px (1280 − 224 de menú − 56 y 42 de márgenes − 15 de
barra de desplazamiento − 2 de borde). A 1280 px la tabla no se desplaza por dentro (el recorrido lo anota como
`tabla-cortada`) y a 375 px sí, dentro de su tarjeta:

- Ancho mínimo en la tabla (`min-w-[860px]`) que no pase de esos 940 px: mantiene el desplazamiento en el celular.
- Columnas de poco valor, como el ID: `hidden 2xl:table-cell` en el encabezado, en las filas y en las filas de carga. Si el
  dato importa, va debajo de otro con `2xl:hidden`: el origen debajo de la descripción, la IP debajo del usuario.
- Texto que cede: `max-w-0 truncate` en la celda, `[title]` con el texto completo y `w-[30%] min-w-[150px]` en el encabezado.
  `truncate max-w-xs` no sirve: sin espacio para cortar, estira la columna hasta 280 px.
- Códigos sin partir y con tope: `<span class="block max-w-[120px] truncate 2xl:max-w-[260px]" [title]="…">`.
- Etiquetas cortas (`Sem 45`, estados): `whitespace-nowrap`. Partidas en dos líneas se ven rotas y el recorrido las anota como
  `etiqueta-partida`.
- `font-mono` no mide igual en todos los sistemas: en Linux ocupa cerca de un 10 % más que en Windows, así que deja margen.
- Prueba con datos largos y con la barra de desplazamiento visible: Playwright la oculta y en Windows resta 15 px.
  Detalle y medidas en `docs/sprint-especial/datos-de-demostracion.md`.

---

## 15. Diálogos y formularios

**Formularios = `p-dialog` + `ReactiveFormsModule`.** Patrón obligatorio (ver
`articulo-form-dialog.ts`):

```ts
@Component({ standalone: true, changeDetection: ChangeDetectionStrategy.OnPush, … })
export class XFormDialog {
  readonly visible = input<boolean>(false);
  readonly item = input<XResponse | null>(null);
  readonly visibleChange = output<boolean>();
  readonly guardado = output<XResponse>();

  readonly form = new FormGroup({
    codigo: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  constructor() {
    // Sincroniza el formulario cada vez que se abre el modal
    effect(() => {
      if (!this.visible()) return;
      this.item() ? this.cargarEdicion(this.item()!) : this.resetNuevo();
    });
  }
}
```

- `p-dialog` con `[modal]="true"` `[dismissableMask]="true"` `[draggable]="false"` `[resizable]="false"`
  y `[style]="{ width: '38rem', maxWidth: '95vw' }"`.
- Controles: `h-9 px-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs`, foco
  `focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] focus:bg-white`.
- Campos requeridos con `<span class="text-red-500">*</span>`; error por control con
  `@if (isInvalid('campo'))` y texto `text-meta text-red-500`.
- Validaciones **espejo del backend** (obligatorios, `maxLength`, mínimos y decimales).
- Botón Guardar con estado `saving()`: spinner `pi pi-spinner animate-spin` + "Guardando...".
- Footer a la derecha con separador `border-t border-[#E2E8F0]`; "Cancelar" neutro.
- **Mapeo de errores estándar en `handleError`**:
  - `409` → conflicto (mensaje de campo/duplicado + toast `warn`);
  - `400` → error general en el cuerpo (`generalError`);
  - `403` → toast `error` "No tienes permiso para realizar esta acción.";
  - otro → mensaje genérico.
- Para modales **no formulario** (solo lectura, confirmaciones, paneles con layout propio) existe
  `shared/components/modal-base` (`app-modal-base`) con slots `[modal-header]`, `[modal-body]`,
  `[modal-footer]`, cierre con Escape, foco atrapado y aviso de cambios sin guardar.
- Al guardar: el diálogo emite `guardado` y **la página** actualiza el store con los métodos
  `*Local` (sin recargar toda la tabla) y muestra el toast.

---

## 16. Toasts y confirmaciones

- `MessageService` (toasts) y `ConfirmationService` (diálogos de confirmación) ya están
  provistos en `app.config.ts`; en `app.html` viven `<p-toast/>` y `<p-confirmdialog/>`.
- Confirmaciones destructivas con `confirmationService.confirm({...})`: `header`, `message` en
  español, `icon: 'pi pi-exclamation-triangle'`, `acceptButtonProps`/`rejectButtonProps`
  (`severity: 'danger'` para desactivar, `'primary'` para reactivar) y la llamada a la API dentro
  de `accept`.
- Sumario de toast: `success` al completar, `warn` en conflictos, `error` en fallos/permiso.
  El `detail` debe identificar el registro (`código – descripción`).

---

## 17. Accesibilidad y detalles de UX

- Todo botón de icono lleva `aria-label` y `pTooltip` (posición `top`/`bottom`/`left` según el
  contexto).
- Filas/nodos interactivos: `tabindex` + manejo de teclado.
- `p-dialog`/`modal-base` ya traen Escape, foco atrapado y `role="dialog"`; no los reimplementes.
- Respeta el `focusRing` del preset (`rgba(37,99,235,0.25)`).
- Estados de carga visibles (skeleton/spinner) y estados vacíos con acciones.
- Microinteracciones discretas: `transition-all`, `hover:*`, `active:scale-98`,
  `animate-pulse`/`animate-spin`; duración de resaltado en `HIGHLIGHT_DURATION_MS`.

---

## 18. Convenciones de código Angular

- **Standalone siempre**: `imports: [...]` en el decorador, sin `NgModules`.
- Componentes de página con `templateUrl`/`styleUrl`; componentes pequeños con `template` inline.
- `ChangeDetectionStrategy.OnPush` en **todos** los componentes.
- Signals para estado, `inject()` para dependencias, `input()/output()` para la API.
- Control flow nativo (`@if`, `@for` con `track`, `@empty`), **no** `*ngIf/*ngFor`.
- Selector de componente `app-kebab-case`; de directiva `appCamelCase` (lo valida ESLint).
- `readonly` en campos inyectados y señales; `private` para lo interno.
- Prettier: 100 columnas, comillas simples, 2 espacios.
- **Comentarios y textos de UI en español**; docstrings `/** … */` para lo no obvio.
- Prohibido `any` en código nuevo (`@typescript-eslint/no-explicit-any` está en `warn`, pero se
  mantiene a raya). Los `warn` preexistentes no deben crecer.

---

## 19. Pruebas

- Runner: **Vitest**. Importar `describe, it, expect` desde `'vitest'`.
- `npm test` (una pasada) debe quedar en verde; se usa `TestBed` para servicios/stores/guards y
  mocks para `AuthService` en specs de rutas.
- Qué se prueba ya y debe seguir probándose:
  - **Rutas y seguridad** (`app/routes.spec.ts`): URL → guards → `data.roles/permission`.
  - **Guards** (`core/guards/guards.spec.ts`).
  - **Auth** (`core/auth/auth.service.spec.ts`) y **stores** (`articulos.store.spec.ts`,
    `notificaciones.store.spec.ts`) incluyendo el **reset al cerrar sesión**.
  - **Páginas** críticas (`articulos.spec.ts`, `users.spec.ts`, `bom.spec.ts`,
    `ejecucion-mrp.spec.ts`, `politicas-lote.spec.ts`, `calendario-fabrica.spec.ts`).
  - **Utils** puros (`date-utils.spec.ts`).
- Ejemplo de mock de sesión:

```ts
const mockAuthService = {
  isAuthenticated: () => true,
  hasAnyRole: () => true,
  hasPermission: () => true,
  logout: () => {},
};
TestBed.configureTestingModule({
  providers: [provideRouter(routes), provideLocationMocks(), { provide: AuthService, useValue: mockAuthService }],
});
```

---

## 20. Checklist para una vista nueva

1. Crear `features/<dominio>/<subfeature>/` con `pages/`, `components/`, `services/`, `models/`.
2. `models/`: interfaces de request/response y labels/opciones.
3. `services/<x>.service.ts`: un método por endpoint con `HttpParams` y `environment.apiUrl`.
4. `services/<x>.store.ts`: signals + `computed` + `reset()` registrado en `SessionResetService`.
5. `components/<x>-tabla.ts` (presentacional) y `<x>-form-dialog.ts` (ReactiveForms + `p-dialog`).
6. `pages/<x>.ts/.html`: cabecera + banner de error + filtros + tabla + modales.
7. `<subfeature>.routes.ts` + registrarlo en `<dominio>.routes.ts` y en `app.routes.ts` (quitar el
   placeholder si existía).
8. Añadir el ítem al `SIDEBAR_MENU` con `permission` (o `roles`) e ícono `pi-*`.
9. Declarar el permiso en `core/permissions/permission.constants.ts` si es nuevo.
10. `./mvnw -B -ntp verify` (backend) y `npm test && npm run build && npm run lint` en verde.
11. Actualizar `routes.spec.ts` y los specs de página; si cambia el diseño, actualizar `docs/arquitectura/frontend-guia.md`.

---

## 21. Ejemplos canónicos y deuda conocida

**Copiar de aquí:**

| Necesidad | Referencia |
|---|---|
| Página de listado completa | `features/catalogo/articulos/pages/articulos.ts|html` |
| Store con filtros/paginación en cliente | `features/catalogo/articulos/services/articulos.store.ts` |
| Tabla nativa (presentacional) | `features/catalogo/articulos/components/articulos-tabla.ts` |
| Formulario en `p-dialog` + errores | `features/catalogo/articulos/components/articulo-form-dialog.ts` |
| Página con `p-table` | `features/mrp/ejecucion/pages/ejecucion-mrp.ts|html` |
| Layout y menú | `layout/main-layout`, `layout/sidebar/*` |
| Modal sin formulario | `shared/components/modal-base/modal-base.ts` |

**Deuda / pendientes conocidos** (no imitar, corregir cuando se toque):

- Los módulos sin backend (HU-26..33) **no tienen entrada en el menú** hasta que exista su API; no
  se usan páginas *placeholder* (se retiraron en la Etapa 7).
- Todas las vistas operativas usan `permissionGuard` (`reportes` migró el 28/10/2026).
- **PrimeNG 22 ignora `styleClass` en `p-select`**: usa `class="w-full ..."` o la lista no toma el
  ancho de su columna. Revisa en el DOM que la clase llegue antes de copiar `styleClass` de código
  viejo.
- Filas de filtros: cada filtro con su título arriba (`<label>` o `<span>`) y la fila con
  `flex flex-wrap items-end gap-3`; controles de la misma altura (en reportes, `h-[2.2rem]`). Un
  interruptor va en su propia columna con título, como los demás.
- Un `<label>` debe apuntar a su control con `for` + `inputId` (el lint no reconoce
  `p-toggleswitch` anidado).
- `styleUrl` con SCSS solo se usa en layout/parametros; el grueso es Tailwind inline. Mantén
  Tailwind para vistas nuevas y reserva SCSS para lo que no se pueda expresar con utilidades.
- Hay `warn` de ESLint preexistentes (~115): no deben aumentar con código nuevo.

---

## 22. Plan de implementación del frontend — Sprint 2

> **Objetivo:** completar la UI de las HU del Sprint 2 cuyo backend ya está terminado
> (`integration/sprint2`), **sin salir de la estructura y los patrones de §1–§21**.
> Fuera de alcance: Sprint 2.5, órdenes de compra/producción reales (HU-26..33), IA (HU-34..36)
> y bitácora (HU-41).

> **Avance de ejecución** (actualizar al cerrar cada etapa):
>
> | Etapa | HU | Estado | Verificación |
> |---|---|---|---|
> | 0 — Preparación común | — | ✅ Hecha | lint 0 errores / 115 warnings |
> | 1 — `compras/proveedores` | HU-25 | ✅ Hecha | `npm test` 135/135 + `npm run build` OK |
> | 2 — `produccion/pedidos-clientes` | HU-16 | ✅ Hecha | `npm test` 148/148 + `npm run build` OK |
> | 3 — `produccion/mps` | HU-17 | ✅ Hecha | `npm test` 158/158 + `npm run build` OK |
> | 4 — ATP (subvista de MPS) | HU-18 | ✅ Hecha | `npm test` 165/165 + `npm run build` OK |
> | 5 — `mrp/pegging` | HU-23 | ✅ Hecha | `npm test` 173/173 + `npm run build` OK |
> | 6 — QA de HU con UI | 19–22, 37, 38, 40, 42 | ✅ Hecha | contratos verificados + `roleGuard`→`permissionGuard` en `mrp/*` |
> | 7 — Limpieza de navegación | — | ✅ Hecha | 173/173 + build + lint 0 errores; placeholders y stubs retirados |

### 22.1 Alcance y estado actual

| HU | Backend (verificado) | Frontend hoy | Acción |
|---|---|---|---|
| **HU-16** Pedidos de clientes | ✅ `demand` · `/api/pedidos-clientes` | ✅ `produccion/pedidos-clientes` (Etapa 2) | Hecha |
| **HU-17** MPS | ✅ `mrp` · `/api/mps` (+`/consolidar`) | ✅ `produccion/mps` (Etapa 3) | Hecha |
| **HU-18** ATP | ✅ `mrp` · `GET /api/mps/atp` | ✅ pestaña en `produccion/mps/atp` (Etapa 4) | Hecha |
| **HU-23** Pegging | ✅ `mrp` · `GET /api/mrp/corridas/{id}/pegging` | ✅ `mrp/pegging` (Etapa 5) | Hecha |
| **HU-25** Proveedores | ✅ `compras` · `/api/proveedores` | ✅ `compras/proveedores` (Etapa 1) | Hecha |
| HU-19/20/21/22/37 | ✅ | UI en `features/mrp/*` (21/22/37 en el diálogo de detalle; sus URLs sueltas redirigen a `/mrp/ejecucion`) | Verificado (§22.9) |
| HU-38/40 | ✅ | UI en `features/reportes` | Verificado (§22.9) |
| HU-42 | ✅ | UI `notificaciones` + navbar (polling 60 s) | Verificado (§22.9) |

**Estado:** las 7 etapas de §22 están cerradas. Verificación E2E por HTTP contra `postgres`:
64/64. Pendiente: prueba en navegador (§22.11.8) y el Sprint 2.5.

**Contratos de referencia (no duplicar aquí):** `docs/sprint-2/demanda/hu16-pedidos-cliente.md`,
`docs/sprint-2/produccion/hu17-mps.md`, `docs/sprint-2/produccion/hu18-atp.md`, `docs/sprint-2/mrp/hu23-pegging.md`,
`docs/sprint-2/compras/hu25-proveedores.md`.

### 22.2 Decisiones estructurales (no negociables)

1. **Dos dominios nuevos**, siguiendo el molde de `inventario/` (path canónico con prefijo +
   alias del placeholder para no romper URLs):
   - `features/compras/` → HU-25.
   - `features/produccion/` → HU-16 (`pedidos-clientes`), HU-17 (`mps`) y HU-18 (`mps`/ATP).
   - HU-23 se agrega **dentro del dominio existente**: `features/mrp/pegging/`.
2. **Permisos, no roles.** El backend ya siembra los permisos (`V15` PEDIDOS, `V16` MPS, `V17`
   PROVEEDORES) y los asigna a los roles. Toda ruta/sidebar/botón de estas HU usa
   `permissionGuard` + `Permissions.*` (se retira `roleGuard`/`isPlaceholder`).
3. **Selección de artículos sin cruzar dominios.** Está prohibido importar `ArticulosService`
   (feature `catalogo`) desde otra feature. Se replica el patrón ya usado por `MrpService`:
   el service propio de la feature expone `getArticulos(filtros)` contra
   `${environment.apiUrl}/api/articulos`, y se importa `ArticuloResponse` de
   `@shared/models/articulo.models` (modelo compartido, permitido).
4. **Un store por feature** con signals + `reset()` registrado en `SessionResetService`;
   las páginas son contenedoras y los componentes presentacionales (§10–§11).
5. **Registrar cada dominio en `app.routes.ts`** con `path: ''` + `loadChildren`, **antes** del
   bloque de placeholders, y **eliminar de ahí** la entrada placeholder correspondiente.
6. **Agregar la zona de eslint** de cada dominio nuevo en `eslint.config.js`
   (`no-restricted-paths`), si no, la regla de fronteras no lo protege (§4).
7. **Actualizar `routes.spec.ts`** por cada ruta nueva o migrada (§7, §19).

### 22.3 Etapa 0 — Preparación común (una sola vez)

**a) `core/permissions/permission.constants.ts`** — añadir los tres bloques:

```ts
  // Pedidos de clientes (HU-16)
  PEDIDOS_CONSULTAR: 'PEDIDOS_CONSULTAR',
  PEDIDOS_CREAR: 'PEDIDOS_CREAR',
  PEDIDOS_EDITAR: 'PEDIDOS_EDITAR',
  PEDIDOS_CANCELAR: 'PEDIDOS_CANCELAR',

  // Plan Maestro de Producción (HU-17/HU-18)
  MPS_CONSULTAR: 'MPS_CONSULTAR',
  MPS_CREAR: 'MPS_CREAR',
  MPS_EDITAR: 'MPS_EDITAR',
  MPS_ELIMINAR: 'MPS_ELIMINAR',

  // Proveedores (HU-25)
  PROVEEDORES_CONSULTAR: 'PROVEEDORES_CONSULTAR',
  PROVEEDORES_CREAR: 'PROVEEDORES_CREAR',
  PROVEEDORES_EDITAR: 'PROVEEDORES_EDITAR',
  PROVEEDORES_DESACTIVAR: 'PROVEEDORES_DESACTIVAR',
```

**b) `eslint.config.js`** — dos zonas nuevas en `zones` (copia el molde existente):

```js
{ target: './src/app/features/compras',    from: './src/app/features', except: ['./compras'],    message: 'No está permitido importar entre dominios.' },
{ target: './src/app/features/produccion', from: './src/app/features', except: ['./produccion'], message: 'No está permitido importar entre dominios.' },
```

**c) Registro de rutas, menú y `routes.spec.ts` — por etapa, no ahora.** Registrar
   `loadChildren` de un dominio cuya carpeta aún no existe **rompe el build**; por eso, en la
   etapa de cada HU se hacen, en el mismo commit:

   - `app.routes.ts`: `{ path: '', loadChildren: () => import('./features/<dominio>/<dominio>.routes').then((m) => m.<DOMINIO>_ROUTES) }`
     **antes** del bloque de placeholders, y se **elimina** la entrada placeholder equivalente.
   - `layout/sidebar/sidebar-menu.config.ts`: `route` canónica, `permission: Permissions.X_CONSULTAR`,
     fuera `roles` y fuera `isPlaceholder`.
   - `routes.spec.ts`: caso URL → guard → `data.permission`.

### 22.4 Etapa 1 — HU-25 Proveedores (crea el dominio `compras`)

**Contrato backend** (`ProveedorController`, permisos `PERMISO_PROVEEDORES_*`):

| Método | Endpoint | Permiso |
|---|---|---|
| GET | `/api/proveedores?razonSocial=&activo=` | CONSULTAR |
| GET | `/api/proveedores/{id}` | CONSULTAR |
| POST | `/api/proveedores` | CREAR |
| PUT | `/api/proveedores/{id}` | EDITAR |
| DELETE | `/api/proveedores/{id}` | DESACTIVAR |
| PUT | `/api/proveedores/{id}/activar` | DESACTIVAR |
| GET | `/api/proveedores/{id}/articulos` | CONSULTAR |
| POST | `/api/proveedores/{id}/articulos` | CREAR |
| PUT | `/api/proveedores/{id}/articulos/{idAsociacion}` | EDITAR |
| DELETE | `/api/proveedores/{id}/articulos/{idAsociacion}` | EDITAR |

**Estructura a crear:**

```
features/compras/
├── compras.routes.ts                 # { compras/proveedores } + alias { proveedores } + { compras } redirect
└── proveedores/
    ├── proveedores.routes.ts         # permissionGuard + Permissions.PROVEEDORES_CONSULTAR
    ├── models/proveedor.models.ts    # ProveedorResponse, ProveedorRequest,
    │                                 # ArticuloProveedorResponse, ArticuloProveedorRequest,
    │                                 # ArticuloProveedorUpdateRequest, filtros
    ├── services/
    │   ├── proveedores.service.ts    # 10 métodos + getArticulos(filtros) para el selector
    │   ├── proveedores.store.ts      # signals + computed + reset() (§10)
    │   └── proveedores.store.spec.ts
    ├── components/
    │   ├── proveedores-tabla.ts          # tabla nativa (§14) + pill activo/inactivo (§12)
    │   ├── proveedor-form-dialog.ts      # p-dialog + ReactiveForms (razón social obligatoria, email)
    │   ├── proveedor-articulos-dialog.ts # sub-tabla de artículos + asociar/editar/quitar
    │   └── proveedor-detalle-dialog.ts   # solo lectura (ModalBase o p-dialog)
    └── pages/
        ├── proveedores.ts / proveedores.html
        └── proveedores.spec.ts
```

**Reglas de negocio a reflejar en la UI:**
- **No hay `codigo`**: el identificador en tabla/rutas es `id` y la etiqueta es `razonSocial`.
- Baja **lógica**: "Desactivar" es `DELETE`; "Reactivar" es el `PUT .../activar` (con confirmación,
  §16). Filtrar con `?activo=true|false`; sin parámetro trae activos e inactivos.
- `email` con formato (`@Email`), `leadTimeDias >= 0`, `precioUnitario >= 0`,
  `tiempoEntregaDias >= 0`; **un solo predeterminado por artículo** (`esPredeterminado`).

**Criterios de aceptación:** crear/editar/desactivar/reactivar proveedor; administrar sus
artículos; filtro por razón social y estado; 409 (razón social duplicada en la empresa) y 400
mostrados como en §15; `npm test` + `npm run build` + `npm run lint` en verde.

### 22.5 Etapa 2 — HU-16 Pedidos de clientes (crea el dominio `produccion`)

**Contrato backend** (`PedidoClienteController`, permisos `PERMISO_PEDIDOS_*`):

| Método | Endpoint | Permiso |
|---|---|---|
| GET | `/api/pedidos-clientes?estado=&cliente=&desde=&hasta=` | CONSULTAR |
| GET | `/api/pedidos-clientes/{id}` | CONSULTAR |
| POST | `/api/pedidos-clientes` | CREAR |
| PUT | `/api/pedidos-clientes/{id}` | EDITAR |
| DELETE | `/api/pedidos-clientes/{id}` → 204 (cancela) | CANCELAR |

**Contrato de datos:** `PedidoRequest { codigoPedido?, cliente, fechaComprometida, lineas[{idArticulo, cantidad}] }`
· `PedidoResponse { id, codigoPedido, cliente, fechaEmision, fechaComprometida, estado, lineas[...] }`
· `EstadoPedido = BORRADOR | CONFIRMADO | EN_PRODUCCION | COMPLETADO | CANCELADO`.

**Estructura a crear:**

```
features/produccion/
├── produccion.routes.ts              # canónicas /produccion/* y alias /pedidos-clientes, /mps, /atp
└── pedidos-clientes/
    ├── pedidos-clientes.routes.ts
    ├── models/pedido.models.ts       # DTOs + ESTADO_PEDIDO_LABELS/COLORS/OPCIONES
    ├── services/pedidos.service.ts   # + getArticulos({ tipo: 'PRODUCTO_TERMINADO' })
    ├── services/pedidos.store.ts     # filtros (cliente, estado, rango de fechas) + computed
    ├── components/
    │   ├── pedidos-tabla.ts          # código, cliente, emisión, comprometida, #líneas, estado, acciones
    │   ├── pedido-form-dialog.ts     # FormArray de líneas (artículo PT + cantidad)
    │   └── pedido-detalle-dialog.ts  # cabecera + líneas en solo lectura
    └── pages/pedidos-clientes.ts / .html / .spec.ts
```

**Notas de diseño:**
- El `pedido-form-dialog` usa `FormArray` (una fila por línea, botón "Agregar línea" / quitar),
  cantidades con `| number:'1.2-4'` (§15).
- **No hay endpoint de transición de estado**: los pedidos nacen `CONFIRMADO`; el estado se
  muestra como pill y "Cancelar" es el `DELETE` (confirmación, §16).
- Filtro por rango de fechas con `p-datepicker` (o dos `input type="date"`) mapeado a `desde`/`hasta`.

### 22.6 Etapa 3 — HU-17 MPS (subfeature `produccion/mps`)

**Contrato backend** (`MpsController`, permisos `PERMISO_MPS_*`):

| Método | Endpoint | Permiso |
|---|---|---|
| GET | `/api/mps?idArticulo=&anio=&semanaDesde=&semanaHasta=` | CONSULTAR |
| GET | `/api/mps/{id}` | CONSULTAR |
| POST | `/api/mps` | CREAR |
| PUT | `/api/mps/{id}` | EDITAR |
| DELETE | `/api/mps/{id}` → 204 | ELIMINAR |
| POST | `/api/mps/consolidar` (`{desde?,hasta?}`) | EDITAR |
| GET | `/api/mps/atp?idArticulo=&anio=&semanaDesde=&semanaHasta=` | CONSULTAR (HU-18) |

**Estructura a crear:**

```
features/produccion/mps/
├── mps.routes.ts                     # '' -> MpsPage ; 'atp' -> AtpPage
├── models/mps.models.ts              # MpsRequest/Response, ConsolidarRequest/Response, DTOs de ATP
├── services/mps.service.ts           # + getArticulos(filtros) para selectores
├── services/mps.store.ts
├── components/
│   ├── mps-tabla.ts                  # grilla artículo × período (anio, semana)
│   ├── mps-form-dialog.ts            # crear/editar fila (artículo, anio, semana, cantidades)
│   └── mps-consolidar-dialog.ts      # rango de fechas → POST /consolidar → toast con `filas`
└── pages/
    ├── mps.ts / .html / .spec.ts      # pestañas: "Grilla MPS" | "ATP" (HU-18)
    └── atp.ts / .html / .spec.ts
```

**Notas de diseño:**
- Grilla con `p-table` (orden por columna y paginación, §14) y cantidades alineadas a la derecha,
  `font-mono`.
- Botón **"Consolidar pedidos firmes"** visible con `*appHasPermission="'MPS_EDITAR'"`; al
  terminar, recargar la grilla y `toast.success` con las filas consolidadas.
- Mostrar siempre la columna `disponibleParaPrometer` (ATP persistido por la consolidación).
- Selector de artículo y de año/semanas en la tarjeta de filtros (§13).

### 22.7 Etapa 4 — HU-18 ATP (subvista `produccion/mps`/ATP)

**Contrato:** `GET /api/mps/atp` → `AtpResponse { idArticulo, codigoArticulo, descripcionArticulo,
unidadMedida, stockInicial, periodos[{ anio, semanaPeriodo, mps, pedidosFirmes, atp }] }`.
`atp` puede ser **negativo** (sobreventa): pintarlo en rojo con `text-[#DC2626]` y tooltip.

**UI:**
- Selector de **artículo** (PT), **año** y **rango de semanas** → consulta el endpoint.
- Tarjeta resumen con `stockInicial`; tabla/heatmap por período: `mps`, `pedidosFirmes`, `atp`.
- Reutiliza `mps.service.ts` (`getAtp(...)`) y los modelos de `mps.models.ts`; la pestaña vive
  dentro de `MpsPage` para no duplicar navegación con `/atp` (que solo redirige).

### 22.8 Etapa 5 — HU-23 Pegging (dentro de `features/mrp`)

**Contrato:** `GET /api/mrp/corridas/{id}/pegging` → `PeggingFilaResponse[]`
`{ id, ordenPlanificadaId, corridaId, articuloId, articuloCodigo, articuloDescripcion,
articuloPadreId, articuloPadreCodigo, pedidoOrigenId, cantidadAsignada, semanaPeriodo }`.

**Estructura a crear (dentro del dominio `mrp` ya existente):**

```
features/mrp/
├── models/mrp.models.ts              # + PeggingFilaResponse
├── services/mrp.service.ts           # + getPegging(corridaId)
└── pegging/
    ├── pegging.routes.ts             # '' -> PeggingPage (permissionGuard MRP_CONSULTAR)
    ├── pages/pegging.ts / .html / .spec.ts
    └── components/pegging-arbol.ts   # pedido → PT → componentes (agrupado por pedidoOrigenId)
```

**Notas de diseño:**
- Reutilizar `MrpService.getCorridas()` para el selector de corrida; admite `?corrida=` por query
  param, de modo que desde `mrp/ejecucion` un botón **"Ver pegging"** navegue con ese id.
- Render del árbol con `p-treetable` o `p-table` con `rowExpansion`; columnas: artículo, cantidad,
  padre y `pedidoOrigenId`. Es un pegging **agregado** (no desagrega por número de orden padre,
  ver `docs/sprint-2/mrp/hu23-pegging.md`); reflejarlo en un texto de ayuda.
- Registrar la ruta en `mrp.routes.ts` y añadir el ítem al grupo **MOTOR MRP** del menú.

### 22.9 Etapa 6 — Verificación de las HU con UI existente

No se reescribe nada; se **prueba contra el backend integrado** y se corrige solo si falla:

| HU | Vista | Qué verificar |
|---|---|---|
| HU-19 | `/mrp/ejecucion` | Ejecutar corrida; historial; matriz (HU-37) con el fix de cruce de año |
| HU-20 | `/mrp/politicas-lote` | GET/PUT de `parametros-planificacion` |
| HU-21 | `/mrp/ejecucion` (detalle) | Órdenes con desfase; `/mrp/ordenes-planificadas` redirige ahí |
| HU-22 | `/mrp/ejecucion` (detalle) | Mensajes de excepción; `/mrp/excepciones` redirige ahí |
| HU-38/40 | `/reportes` | Inventario proyectado/faltantes + exportación Excel/PDF |
| HU-42 | navbar + `/notificaciones` | Resumen, marcado como leído, polling |

Además: migrar los `roleGuard` de `mrp/*` a `permissionGuard` (los permisos `MRP_CONSULTAR` y
`MRP_EJECUTAR` ya están declarados en frontend) y quitar los `// TODO` correspondientes.

### 22.10 Orden, dependencias y estimación relativa

| Orden | Etapa | Depende de | Tamaño |
|---:|---|---|---|
| 0 | Preparación (permisos, eslint, rutas, sidebar) | — | S |
| 1 | HU-25 Proveedores (crea `compras`) | Etapa 0 | M |
| 2 | HU-16 Pedidos (crea `produccion`) | Etapa 0 | M |
| 3 | HU-17 MPS | HU-16 (consolida pedidos firmes) | M |
| 4 | HU-18 ATP | HU-17 | S |
| 5 | HU-23 Pegging | — (MRP ya existe) | M |
| 6 | Verificación HU-19/20/21/22/37/38/40/42 | — | S–M |

### 22.11 Definition of Done (por etapa)

1. `npm test` en verde (specs del store, de la página y del diálogo de formulario agregados).
2. `npm run build` y `npm run lint` en verde, **sin aumentar** los `warn` preexistentes.
3. `routes.spec.ts` cubre la ruta nueva (URL → `permissionGuard` → `data.permission`).
4. Ruta registrada con `path: ''` + `loadChildren`; placeholder eliminado de `app.routes.ts`.
5. Ítem de sidebar con `permission` (sin `isPlaceholder`); zona eslint del dominio creada.
6. Permisos nuevos declarados en `permission.constants.ts` y botones protegidos con
   `*appHasPermission` / `computed(() => auth.hasPermission(...))`.
7. El store registra su `reset()` en `SessionResetService`.
8. Prueba manual end-to-end contra el backend (perfil `test` o `postgres`): alta, edición y baja.
9. Actualizar el estado de §22.1 y el doc de la HU en `docs/` si cambia el contrato.

### 22.12 Riesgos y decisiones abiertas

- **Páginas sueltas de HU-21/22 — resuelto en la Etapa 7:** las HU-21 y HU-22 tienen UI en el
  diálogo de detalle de corrida (`corrida-detalle-dialog`, pestañas Órdenes/Matriz/Excepciones)
  junto con la HU-37. Se retiraron los ítems de sidebar y se borraron los stubs; las URLs
  `/mrp/ordenes-planificadas` y `/mrp/excepciones` **redirigen** a `/mrp/ejecucion` para no romper
  enlaces. Las ventanas *placeholder* de HU-26..33 (`/solicitudes-compra`, `/ordenes-compra`,
  `/ordenes-produccion`, `/registrar-consumo`) también se retiraron del menú y de las rutas, y se
  eliminó el componente `PlaceholderFeature` y la bandera `isPlaceholder`. Esos módulos no tendrán
  entrada en el menú hasta que exista su backend.
- **Verificación E2E**: hecha contra el backend integrado con perfil `postgres`/Flyway on
  (base limpia: Flyway aplicó **V1..V17 de cero sin colisiones**). El E2E por HTTP —las mismas
  llamadas que hace la UI— cubrió **64/64** verificaciones (HU-16, 17, 18, 19/21/22/37, 23, 25, 38,
  40 y 42). Halló y corrigió un 500 real en `GET /api/notificaciones`
  (`NotificacionRepository.filtrar`), invisible en H2. Detalle en `docs/sprint-2/bitacora-integracion.md` (Fase 4).
  Falta solo la prueba **en navegador** (§22.11.8).

- **Permisos sembrados vs. base existente:** `V15`–`V17` asignan los permisos al aplicar Flyway;
  en bases ya migradas hay que confirmar que los roles (JEFE_PRODUCCION, PLANIFICADOR, COMPRADOR)
  los reciben antes de cambiar de `roleGuard` a `permissionGuard`.
- **`/mps` y `/atp`:** se mantienen como *alias* que redirigen a la ruta canónica para no romper
  enlaces; el estado activo del menú usa la ruta canónica.
- **Sin endpoint de transición de estados en pedidos:** la UI no debe ofrecer "pasar a
  EN_PRODUCCION/COMPLETADO" (no existe API).
- **Pegging agregado:** no desagrega por orden padre; documentar la limitación en la UI.
- **Esquema autoritativo `V11`:** pedidos, MPS y proveedores usan las tablas de
  `V11__sprint2_5_saas.sql`; cualquier campo nuevo implica migración, no un cambio de DTO a la ligera.
