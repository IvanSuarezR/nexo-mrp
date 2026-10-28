# Sprint 2 — Planificación MRP

Estado al 28/10/2026: las 13 HU comprometidas están integradas en `staging-main` (backend + UI) y
verificadas de punta a punta. Ver [verificacion-2026-10-28.md](verificacion-2026-10-28.md).

## Documentos por módulo

| Módulo | HU | Documento | Código backend | Ruta UI |
|---|---|---|---|---|
| Demanda | HU-16 Pedidos de clientes | [demanda/hu16-pedidos-cliente.md](demanda/hu16-pedidos-cliente.md) | `demand` | `/produccion/pedidos-clientes` |
| Producción | HU-17 Plan Maestro (MPS) | [produccion/hu17-mps.md](produccion/hu17-mps.md) | `mrp/Mps*` | `/produccion/mps` |
| Producción | HU-18 ATP | [produccion/hu18-atp.md](produccion/hu18-atp.md) | `mrp/MpsService` | pestaña ATP del MPS |
| MRP | HU-19 Cálculo MRP, HU-20 Lotes | [mrp/hu19-hu20-calculo-mrp-y-lotes.md](mrp/hu19-hu20-calculo-mrp-y-lotes.md) | `mrp/MrpService` | `/mrp/ejecucion`, `/mrp/politicas-lote` |
| MRP | HU-21 Órdenes, HU-22 Excepciones, HU-37 Matriz | endpoints `/corridas/{id}/ordenes`, `/excepciones` y `/matriz` en [mrp/hu19-hu20-calculo-mrp-y-lotes.md](mrp/hu19-hu20-calculo-mrp-y-lotes.md) §1 | `mrp/MrpController` | detalle de la corrida |
| MRP | HU-23 Pegging | [mrp/hu23-pegging.md](mrp/hu23-pegging.md) | `mrp/MrpService.generarPegging` | `/mrp/pegging` |
| Compras | HU-25 Proveedores | [compras/hu25-proveedores.md](compras/hu25-proveedores.md) | `compras` | `/compras/proveedores` |
| Reportes | HU-38 Inventario proyectado, HU-40 Exportación | [reportes/hu38-hu40-reportes-y-exportacion.md](reportes/hu38-hu40-reportes-y-exportacion.md) | `reports` | `/reportes` |
| Notificaciones | HU-42 Alertas | sección HU-42 de [bitacora-integracion.md](bitacora-integracion.md) | `notification` | `/notificaciones` + campana |

## Transversales

- [bitacora-integracion.md](bitacora-integracion.md): cómo se unificaron las ramas del Sprint 2,
  decisiones (esquema de V14 autoritativo, renumeración Flyway) y defectos corregidos.
- [guia-integracion-mrp-reportes.md](guia-integracion-mrp-reportes.md): contratos backend↔frontend
  de MRP y reportes (fórmulas APICS y casos de lote).
- [verificacion-2026-10-28.md](verificacion-2026-10-28.md): última verificación y hallazgos.

## Migraciones Flyway del Sprint 2

| Versión | Contenido |
|---|---|
| V11 | Notificaciones (HU-42), aplicada en producción |
| V12 | Permisos MRP y reportes |
| V13 | Parámetro POQ |
| V14 | Esquema SaaS 2.5 (empresa, pedidos, MPS, proveedores, tablas MRP) |
| V15 | Permisos `PEDIDOS` |
| V16 | Permisos `MPS` |
| V17 | Permisos `PROVEEDORES` |
