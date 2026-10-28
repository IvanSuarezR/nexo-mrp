# Verificación del Sprint 2 — 28/10/2026

Verificación de punta a punta de todos los módulos del Sprint 2 (y del Sprint 1 del que dependen)
sobre `staging-main` (`b6a8cce`, idéntica a lo desplegado en producción el 21/10).

## Entorno

| Pieza | Versión |
|---|---|
| Backend | Java 25.0.2, Spring Boot 4.1.1, perfil `postgres` (Flyway on, `ddl-auto=validate`) |
| Base de datos | PostgreSQL 18.3 local, base nueva y vacía (`nexomrp_verify_sp2`) |
| Frontend | Node 24.21 (`.tools/`), Angular 22, `ng serve` contra el backend local |

## Resultado

| Verificación | Resultado |
|---|---|
| `./mvnw -B -ntp verify` (perfil `test`, H2) | ✅ 93 pruebas, 0 fallos |
| `npm test` | ✅ 23 archivos, 173 pruebas |
| `npm run build` | ✅ (aviso de presupuesto: bundle inicial 841 kB > 500 kB) |
| `npm run lint` | ✅ 0 errores, 115 advertencias (accesibilidad y estilo) |
| Flyway sobre PostgreSQL limpio | ✅ V1…V17 aplicadas, esquema validado por Hibernate |
| E2E de API (`scripts/e2e-sprint2.py`) | ✅ 75/76 (la falla es multi-tenant, ver abajo) |
| Recorrido de la UI (navegador) | ✅ sin errores de consola; todas las llamadas `/api` en 200 |

### E2E de API por historia

| HU | Verificaciones | Qué se comprobó |
|---|---:|---|
| HU-01 Autenticación | 4 | login, clave errada rechazada, `/me` sin contraseña, 401 sin token |
| HU-02/03 Usuarios, roles, permisos | 10 | alta de usuario, respuesta sin hash, login del usuario, 403 en `/api/users`, proveedores y MRP para ALMACENERO |
| HU-04 Configuración | 3 | parámetros, unidades, calendario |
| HU-05/06/13 Artículos | 9 | alta, búsqueda, ABC, parámetros de planificación |
| HU-07/08 BOM | 3 | BOM activo, explosión e implosión |
| HU-10/11/12 Inventario | 7 | almacén, ubicación, entrada, salida sin stock rechazada, saldos, kardex |
| HU-16 Pedidos | 7 | alta (CONFIRMADO), fecha pasada rechazada, edición, listado, cancelación lógica |
| HU-17/18 MPS y ATP | 4 | fila MPS, consolidación de pedidos firmes, ATP |
| HU-19/20/21 MRP | 7 | corrida, detalle con artículos procesados, órdenes con desfase, lotes CANTIDAD_FIJA y POQ |
| HU-22 Excepciones | 1 | `LEAD_TIME_VENCIDO` para un producto con lead time mayor que el plazo del pedido |
| HU-23 Pegging | 1 | componente rastreado hasta el pedido de origen |
| HU-37 Matriz | 2 | matriz por artículo y períodos en orden cronológico (año, semana) |
| HU-38/40 Reportes | 6 | inventario proyectado, faltantes, acción recomendada, Excel (`PK`) y PDF (`%PDF`) |
| HU-42 Notificaciones | 5 | listado, resumen, preferencias, marcado, alerta generada por una excepción MRP |
| HU-25 Proveedores | 8 | alta, duplicado 409, artículos suministrados, baja lógica y reactivación |

## Defectos encontrados y corregidos

| # | HU | Defecto | Corrección |
|---|---|---|---|
| 1 | HU-19 | `GET /api/mrp/corridas` y `/corridas/{id}` devolvían `totalArticulosProcesados = 0` (valor fijo); la UI mostraba "Artículos: 0" con órdenes generadas. | Se cuenta los artículos distintos de la matriz de la corrida (`MrpMatrizPeriodoRepository.countArticulosByCorridaId`). |
| 2 | HU-37/38/40 | La matriz se ordenaba solo por semana: con el horizonte cruzando el fin de año, las semanas 1–2 de 2027 aparecían antes que la 44 de 2026 (matriz, reporte, Excel y PDF). | Orden por `anio, periodoSemana` en las consultas y en `ReportService`. Faltantes se ordenan por fecha estimada. |
| 3 | HU-38 | La acción recomendada de faltantes comparaba `clasificacionAbc.contains("FABRICADO")`; como la clase es A/B/C, **siempre** devolvía `COMPRA`, también para productos fabricados. | Se usa el origen del artículo (`FABRICADO` → `PRODUCCION`). El ítem de inventario expone `origen`. |
| 4 | HU-22/42 | `NotificacionService.registrarExcepcionMrp` no se llamaba desde ningún lugar: las alertas "Excepción MRP" nunca se generaban. | `MrpService` notifica cada mensaje de excepción persistido a administradores y planificadores (deduplicado por corrida y excepción). |

Pruebas añadidas: `MrpIntegrationTest` (artículos procesados en listado/detalle y excepción → notificación),
`ReportIntegrationTest` (acción según origen). Las suites MRP limpian `notificacion` antes de borrar usuarios.

## Hallazgo pendiente (alcance del Sprint Especial, HU-48/HU-49)

**Aislamiento multi-tenant incompleto.** En `staging-main`:

- `TenantInterceptor` deja que la cabecera `X-Tenant-Id` reemplace el `empresaId` del JWT para
  **cualquier** usuario (el comentario dice "solo si no vino en el JWT o si es superadmin", pero el
  código no lo aplica). `ev-H` ya lo corrige (solo SUPER_ADMIN).
- Varios servicios no filtran por `id_empresa`: `CatalogService.listar` (`findAllWithUnidad`), el
  cálculo MRP (procesa todos los artículos), `BomService`, `InventoryService`,
  `NotificacionService`, `UsuarioService`, `RolService` y `SettingsService`.

Hoy no hay fuga real porque solo existe la empresa 1, pero bloquea el criterio 6 de la HU-49 ("una
solicitud sobre otra empresa se rechaza sin revelar sus datos") y el aislamiento de la HU-48. Se
resuelve en la rama `ivan`.

## Cómo repetir la verificación

```bash
# 1. Base desechable en PostgreSQL local
psql -U postgres -c "CREATE DATABASE nexomrp_verify_sp2"
# 2. Archivo local (ignorado por git) con NEXO_ADMIN_EMAIL, NEXO_ADMIN_PASSWORD y
#    DB_URL=jdbc:postgresql://localhost:5432/nexomrp_verify_sp2
# 3. Backend con perfil postgres (variables de .env + .env.verify.local)
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
# 4. E2E
python scripts/e2e-sprint2.py http://localhost:8080 .env.verify.local
```
