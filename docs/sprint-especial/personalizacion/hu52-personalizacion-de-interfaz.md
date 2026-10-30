# HU-52 · Personalización de interfaz y branding

Cada empresa adapta la apariencia de NexoMRP: colores, modo claro u oscuro, logo, idioma y menú.
Responsable: Daniel Martinez Bonilla (rama `Martinez`); portado a `staging-main` sobre el modelo de
tenant canónico (`Long idEmpresa` + `config/tenant`).

## Qué se personaliza

| Opción | Detalle |
|---|---|
| Colores | Nueve temas listos o colores propios: **principal** (botones, enlaces, opción activa), **del menú** (fondo del menú) y **de acento** (avisos); todos con contraste mínimo 4.5:1 |
| Modo | `CLARO` u `OSCURO`: el modo **predeterminado** de la empresa. Cada persona puede elegir otro ([abajo](#apariencia-de-cada-persona-30102026)) |
| Logo | PNG, JPG o SVG de hasta 2 MB; se guarda en la base (`bytea`) |
| Idioma | Español o inglés (`@ngx-translate`, archivos `public/i18n/es.json` y `en.json`) |
| Menú | Lateral o superior, colapsado o no, y ocultar u ordenar sus opciones |

La configuración es por empresa (`tenant_ui_config`, una fila por `id_empresa`, migración `V36`).
Cada cambio guarda quién lo hizo, cuándo y desde qué IP, y publica un evento de auditoría.

## API

| Endpoint | Uso |
|---|---|
| `GET /api/tenant/ui-config` | Configuración de la empresa del usuario, con `nombreEmpresa` (razón social) para la app móvil |
| `PUT /api/tenant/ui-config` | Guardar (Admin o permiso `PERSONALIZACION_EDITAR`) |
| `POST /api/tenant/ui-config/logo` · `DELETE …/logo` | Subir o quitar el logo (ídem) |
| `POST /api/tenant/ui-config/reset` | Volver a los valores por defecto (ídem) |
| `GET /api/tenant/ui-config/logo` | Logo de la empresa |
| `GET /api/public/tenant-ui-config[/logo]` | Colores y logo antes de iniciar sesión (pantalla de login) |

## Seguridad del logo

- Se valida el tipo real del archivo, no solo la extensión, y el tamaño máximo.
- Los SVG se analizan como XML sin `DOCTYPE`, entidades externas ni instrucciones de procesamiento.
  Se rechazan los elementos `script` y `foreignObject`, los atributos `on*`, las URI `javascript:` y
  `data:`, y cualquier referencia que no sea interna (`#id`).

## Pantalla

**Administración › Personalización** (`/personalizacion`; Admin o un rol con `PERSONALIZACION_EDITAR`,
con `permissionGuard`), en tarjetas:

- **Tema de color**: un clic aplica un tema listo; "Ajustar colores" muestra los tres colores con lo
  que pinta cada uno, el texto que tendrá encima ("Aa") y si es legible.
- **Apariencia predeterminada**: claro u oscuro, con una miniatura de cada uno.
- **Logotipo**: se arrastra o se elige; se ve sobre fondo claro y sobre el color del menú.
- **Idioma y menú**: español o inglés, menú lateral o superior y si inicia contraído.
- **Elementos del menú**: interruptor para mostrar u ocultar, **Mostrar todas**, y orden dentro de
  cada sección arrastrando por el asa (`cdkDrag` del CDK de Angular, `soltarEnGrupo`) o con las
  flechas, que siguen para el teclado (las opciones de la plataforma no se listan).
- Vista previa de la aplicación con los colores y el modo elegidos, y una barra fija que avisa si hay
  cambios sin guardar, con **Descartar** y **Guardar cambios**. Lo que se prueba se ve al instante en
  toda la aplicación; si se sale sin guardar, vuelve la configuración guardada.

El menú superior (`layout/top-menu`) y el tema (`core/theme/tenant-theme.service.ts`) aplican la
configuración al iniciar sesión. La app móvil usa el mismo color primario y modo.

## Modo oscuro

`TenantThemeService` pone `data-theme="dark"` en `<html>`. Con ese atributo:

- Los tokens del tema (`bg-card`, `text-ink`, `border-line`, `bg-subtle`…) toman sus valores oscuros
  (`styles.scss`).
- PrimeNG usa su esquema oscuro (`darkModeSelector` en `app.config.ts`, valores en
  `core/theme/nexo-preset.ts`): diálogos, tablas, campos, menús y avisos.
- `core/theme/_tema-oscuro.scss` adapta las clases de Tailwind que usan las pantallas (grises, tintes
  claros y textos de color).

Las pantallas usan los tokens del tema en lugar de colores fijos, así el modo oscuro y el color de la
empresa llegan a todas (guía en `docs/arquitectura/frontend-guia.md`, sección 12).

## Permiso de personalización (30/10/2026)

Antes solo el rol ADMINISTRADOR personalizaba. Ahora también un rol propio con el permiso
`PERSONALIZACION_EDITAR` (por ejemplo, alguien de diseño):

- Catálogo de `RolBaseService` (perfil `local`) y migración `V42` (perfil `postgres`), asignado al
  rol ADMINISTRADOR.
- `TenantUiConfigController`: `hasRole('ADMINISTRADOR') or hasAuthority('PERMISO_PERSONALIZACION_EDITAR')`
  en guardar, logo y restablecer.
- Web: `Permissions.PERSONALIZACION_EDITAR`, la ruta con `permissionGuard`, el menú con `permission`
  y la etiqueta "Personalización de la empresa" en los diálogos de roles.
- Asistente del manual: el tema **personalizar** pide ese permiso, no el nivel Admin, en la web y en
  el celular.

## Apariencia de cada persona (30/10/2026)

El modo de la empresa pasa a ser el **predeterminado**. Cada persona elige el suyo en
**Configuración** (web) o **Ajustes** (app): **Como la empresa**, **Claro**, **Oscuro** o **Según el
dispositivo**.

- Columna `usuario.tema_preferido` (`V42`, `CLARO`/`OSCURO`/`SISTEMA`; NULL = como la empresa);
  `PUT /api/auth/me/preferencias {tema}`; `tema` en `/api/auth/login` y `/api/auth/me`.
- Web: `TenantThemeService.establecerTema` combina la elección con el `modoTema` de la empresa
  (`modoEfectivo`), sigue al sistema con `matchMedia` y recuerda la última elección en `localStorage`
  (`nexomrp.tema`) para no mostrar un destello claro al cargar. La luna o el sol de la barra superior y
  el interruptor **Modo oscuro** del menú de usuario cambian y guardan.
- App: `TemaPropio` (`lib/tema.dart`) con la misma regla; la elección viaja en la cuenta, así que lo
  que se elige en la web llega al teléfono y al revés.

## Pruebas

- Backend: `TenantUiConfigServiceTest` y `TenantUiConfigControllerTest` (validaciones, logo, SVG
  peligroso, permisos).
- Frontend: `tenant-theme.service.spec.ts`, `tenant-theme.preferencia.spec.ts` (elección propia
  frente al modo de la empresa) y las pruebas de la pantalla de personalización.
- `PreferenciasUsuarioIntegrationTest`: guarda la apariencia y la devuelve en `/api/auth/me`.
- `AsistenteAyudaIntegrationTest`: un rol con `PERSONALIZACION_EDITAR` recibe el tema **personalizar**
  en la web y en el celular.
