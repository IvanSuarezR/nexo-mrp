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

## Estado real en las ramas (observado el 28/10/2026, sin integrar)

`staging-main` y `main` contienen solo el Sprint 2. El trabajo del Sprint Especial está repartido:

| HU | Dónde está | Estado observado |
|---|---|---|
| HU-48 | `ev-H` (y `bruno`, que la contiene) | Paquete `saas` (planes, registro, suscripciones, pagos Stripe/QR, onboarding, cuotas y *gating* de módulos), migraciones V18–V32 |
| HU-49 | rama `ivan` (nueva) | Pendiente. `ev-H` ya trae base: `tipoUsuario` SUPER_ADMIN en el JWT, `super-admin.guard.ts`, cabecera `X-Tenant-Id` solo para SUPER_ADMIN |
| HU-50 | — | **No hay implementación** (solo auditoría de pagos `PagoAuditoria`). La tabla `caja_negra_log` existe en V14 sin código |
| HU-51 | `bruno` | `QbeReportService`, tablero BI y gráficos dinámicos |
| HU-52 | `Martinez` | Pantalla de personalización y `V15__personalizacion_interfaz_tenant.sql`, sobre una base antigua (`main` del 14/10) |
| HU-53 | — | **No hay implementación** (tabla `backup_empresa_registro` en V14 sin código) |
| HU-54 | — | **No hay implementación** (sin `@zxing` en el frontend) |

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
