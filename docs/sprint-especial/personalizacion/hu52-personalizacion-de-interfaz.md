# HU-52 · Personalización de interfaz y branding

Cada empresa adapta la apariencia de NexoMRP: colores, modo claro u oscuro, logo, idioma y menú.
Responsable: Daniel Martinez Bonilla (rama `Martinez`); portado a `staging-main` sobre el modelo de
tenant canónico (`Long idEmpresa` + `config/tenant`).

## Qué se personaliza

| Opción | Detalle |
|---|---|
| Colores | Primario, secundario y acento (`#RRGGBB`) |
| Modo | `CLARO` u `OSCURO` |
| Logo | PNG, JPG o SVG de hasta 2 MB; se guarda en la base (`bytea`) |
| Idioma | Español o inglés (`@ngx-translate`, archivos `public/i18n/es.json` y `en.json`) |
| Menú | Lateral o superior, colapsado o no, y ocultar u ordenar sus opciones |

La configuración es por empresa (`tenant_ui_config`, una fila por `id_empresa`, migración `V36`).
Cada cambio guarda quién lo hizo, cuándo y desde qué IP, y publica un evento de auditoría.

## API

| Endpoint | Uso |
|---|---|
| `GET /api/tenant/ui-config` | Configuración de la empresa del usuario |
| `PUT /api/tenant/ui-config` | Guardar (solo Admin) |
| `POST /api/tenant/ui-config/logo` · `DELETE …/logo` | Subir o quitar el logo (solo Admin) |
| `POST /api/tenant/ui-config/reset` | Volver a los valores por defecto (solo Admin) |
| `GET /api/tenant/ui-config/logo` | Logo de la empresa |
| `GET /api/public/tenant-ui-config[/logo]` | Colores y logo antes de iniciar sesión (pantalla de login) |

## Seguridad del logo

- Se valida el tipo real del archivo, no solo la extensión, y el tamaño máximo.
- Los SVG se analizan como XML sin `DOCTYPE`, entidades externas ni instrucciones de procesamiento.
  Se rechazan los elementos `script` y `foreignObject`, los atributos `on*`, las URI `javascript:` y
  `data:`, y cualquier referencia que no sea interna (`#id`).

## Pantalla

**Administración › Personalización** (`/personalizacion`, solo Admin): formulario con vista previa en
vivo; el menú superior (`layout/top-menu`) y el tema (`core/theme/tenant-theme.service.ts`) aplican la
configuración al iniciar sesión. La app móvil usa el mismo color primario y modo.

## Pruebas

- Backend: `TenantUiConfigServiceTest` y `TenantUiConfigControllerTest` (validaciones, logo, SVG
  peligroso, permisos).
- Frontend: `tenant-theme.service.spec.ts` y las pruebas de la pantalla de personalización.
