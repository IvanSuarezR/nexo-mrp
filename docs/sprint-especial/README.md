# Sprint Especial (Sprint 2.5) — Plataforma SaaS

Tres semanas. Siete requisitos transversales del docente, comunes a todos los grupos. Enunciado
original en [requisitos-docente.txt](requisitos-docente.txt); DDL de referencia del esquema en
[../base-de-datos/db2.5.txt](../base-de-datos/db2.5.txt).

## Historias de usuario (documento del grupo, §10.4)

| HU | Requisito | Responsable | PHU |
|---|---|---|---:|
| HU-48 | Solución universal: SaaS, planes y suscripciones | Huarachi Layme Eva Maribel | 8 |
| HU-49 | Gestión de tres niveles de usuarios | Suarez Rosales Ivan Joel | 8 |
| HU-50 | Seguridad y auditoría forense (bitácora inmutable) | Yavita Cardozo Jose Daniel | 8 |
| HU-51 | Reportes avanzados, QBE y dashboard BI | Hidalgo Bruno Rodrigo Alberto | 8 |
| HU-52 | Personalización de interfaz y branding | Martinez Bonilla Daniel Efrain | 5 |
| HU-53 | Respaldo y restauración de datos | Pizarro Limpias Carlos | 8 |
| HU-54 | Escaneo óptico y hardware de planta | Pizarro Limpias Carlos | 4 |

El documento del grupo marca las siete como "Completado", pero eso no coincide con el código.

## Estado real en las ramas (revisado el 28/10/2026, sin integrar)

`staging-main` y `main` contienen solo el Sprint 2. Ningún compañero subió commits nuevos desde el
27/10. Pruebas ejecutadas en cada rama:

| Rama | Backend (`verify`) | Frontend (`test` / `build` / `lint`) |
|---|---|---|
| `ev-H` (`91ad08f`) | ✅ 168/168 | ✅ 186/186 · build OK · 0 errores |
| `bruno` (`f089eed`) | ✅ 172/172 | ✅ 186/186 · build OK · 0 errores |
| `Martinez` (`6818778`) | ❌ 46/48: `AuthFlowIntegrationTest` (el ADMINISTRADOR ya no recibe todos los permisos) | ❌ 110/111: `sidebar-menu.spec` espera 19 ítems y hay 20 · build OK |

Estado por historia frente a sus criterios de aceptación:

| HU | Responsable | Rama | Hecho | Falta |
|---|---|---|---|---|
| HU-48 | Eva Huarachi | `ev-H` | Planes Gratis/Básico/Intermedio/Avanzado con límites y módulos, registro de empresa con pago (Stripe sandbox / QR con aprobación), suscripción ACTIVA con vigencia mensual o anual, aislamiento con `@TenantId` de Hibernate y pruebas, panel "Mi suscripción", panel de empresas para SUPER_ADMIN | El registro no pide ciudad ni correo/teléfono corporativo (usa los del administrador) |
| HU-49 | Ivan Suarez | `ivan` | Base en `ev-H`: `tipoUsuario` SUPER_ADMIN en el JWT, `super-admin.guard.ts`, `X-Tenant-Id` solo para SUPER_ADMIN, credencial semilla bloqueada (V30) | Toda la HU. Ojo: en `ev-H` el SUPER_ADMIN puede gestionar usuarios de cualquier empresa (`/api/users`), lo que contradice el criterio 2 |
| HU-50 | Jose Daniel Yavita | — | Nada (sus únicos commits son de pedidos del Sprint 2). La tabla `caja_negra_log` existe en V14 sin código | **Toda la HU**: filtro HTTP de auditoría, cadena SHA-256, disparadores de inmutabilidad, consulta con filtros, verificación de integridad y pantalla |
| HU-51 | Bruno Hidalgo | `bruno` | QBE por formulario y en lenguaje natural, exportación, tablero BI con gráficos (barras, dona, tendencia), reportes HU-38/40 | Guardar y reutilizar consultas; reportes de plataforma para el SUPER_ADMIN; la pantalla muestra "Sprint 2.5 Especial" y textos como "estilo Power BI" |
| HU-52 | Daniel Martinez | `Martinez` | Colores, modo claro/oscuro, logo ≤ 2 MB (PNG/JPG/SVG), idioma es/en con i18n, menú lateral/superior, ítems ocultables, vista previa | Pruebas en rojo; base antigua (14/10) con el modelo de tenant incompatible, una `V14` duplicada de proveedores y `V15` ocupada; muestra "HU-42" en notificaciones |
| HU-53 | Carlos Pizarro | — | Nada (sin commits desde septiembre). La tabla `backup_empresa_registro` existe en V14 sin código | **Toda la HU**: respaldo manual y programado por empresa según el plan, restauración y aviso del resultado |
| HU-54 | Carlos Pizarro | — | Nada | **Toda la HU**: escaneo de códigos de barras/QR con la cámara (p. ej. en movimientos de inventario), validación y aviso si falla el dispositivo |

Etiquetas "HU-xx" visibles: `staging-main` ya no tiene ninguna (commit `aa6765e`). En las ramas
siguen apareciendo: `ev-H` y `bruno` en las pestañas del detalle de corrida MRP ("Matriz MRP por
Artículo (HU-37)", "Órdenes Planificadas (HU-21)", "Mensajes de Excepción (HU-22)"); `bruno`
también "Sprint 2.5 Especial" en Reportes; `Martinez` "HU-42" en Notificaciones. Hay que quitarlas
al integrar.

## Riesgos de integración

1. **Flyway V11 en `ev-H`/`bruno`.** Ambas ramas parten de `integration/sprint2` antes de la
   corrección `5298d35`: tienen `V11__sprint2_5_saas.sql` y `V14__hu42_notificaciones.sql`, al revés
   de lo desplegado en producción (`V11__hu42_notificaciones.sql`, `V14__sprint2_5_saas.sql`).
   Mergearlas tal cual rompe la validación de Flyway en Cloud SQL. Hay que conservar la numeración
   de `staging-main` y renumerar lo nuevo de V18 en adelante.
2. **`Martinez` usa V15**, que ya ocupan los permisos de pedidos. Su migración debe ir después de
   la última de `ev-H` (V33+), y su código debe portarse al modelo de tenant canónico
   (`Long idEmpresa` + `config/tenant`).
3. **Aislamiento multi-tenant incompleto** (afecta a HU-48 y HU-49): varios servicios no filtran
   por `id_empresa`. Detalle en [../sprint-2/verificacion-2026-10-28.md](../sprint-2/verificacion-2026-10-28.md).

## Plan de ramas

- `ivan`: HU-49 (tres niveles de usuario, validación de empresa en cada operación).
- `staging-main`: integración del resto (HU-48, 50–54) tras resolver los riesgos anteriores.
- `main`: solo cuando `staging-main` esté estable (cada push despliega a producción).
