# HU-09 y HU-39 — Versiones de la lista de materiales y tablero de KPIs

Rama `feature/sp3-hu09-33-39-bom-kpis`. Migración `V57__versiones_de_bom.sql`. Pantallas **Productos y BOM › Estructuras (BOM)** y
**Reportes › Tablero BI**. La HU-33 (mermas), del mismo integrante, se entregó con producción:
[hu30-33-ordenes-de-produccion.md](../produccion/hu30-33-ordenes-de-produccion.md); la librería de Python del requisito 4, en
[libreria-python-analitica.md](../../sprint-especial/reportes/libreria-python-analitica.md).

## HU-09 Versiones de la BOM

Cambiar la receta de un producto ya no borra la anterior: cada cambio es una versión con vigencia.

| Estado | Qué significa |
|---|---|
| Activa | La que rige hoy (una por producto) |
| Programada | Rige desde una fecha futura |
| Borrador | En preparación; no la usa nadie |
| Inactiva | Reemplazada; queda para consulta con su vigencia (desde–hasta) |

- **Nueva versión (copia como borrador)** copia la versión elegida con una nota ("Cambio de pino a cedro"). Se edita sin tocar la vigente.
- **Activar versión**: desde hoy reemplaza a la activa, que queda inactiva hasta ayer. **Activar desde una fecha** la deja
  *Programada*; pasa a ser la activa en la primera corrida del MRP desde esa fecha.
- **El MRP explota cada semana con la versión que rige esa semana**: si el cambio de pino a cedro empieza en dos semanas, las
  órdenes de las semanas siguientes ya piden cedro. La producción (HU-31, HU-32) usa la versión vigente al liberar y cerrar.

`V57` agrega `version`, `vigente_desde`, `vigente_hasta` y `nota_version` a `bom`, el estado `PROGRAMADA`, y numera las BOM que ya
existían como versión 1 vigente desde su fecha. API: `POST /api/boms/{id}/versiones` (`BOM_CREAR`) y `POST /api/boms/{id}/activar`
(`BOM_EDITAR`). Prueba: `BomVersionIntegrationTest` (copia, activación inmediata y programada, explosión por semana en el MRP).

## HU-39 Tablero de KPIs

**Indicadores clave** al inicio del **Tablero BI**: cada indicador trae su valor, cómo se calculó y un semáforo (*En meta*,
*Por debajo*, *Lejos de la meta*, *Sin datos*). Ventana: los últimos 90 días.

| Indicador | Cálculo | En meta | Por debajo |
|---|---|---|---|
| Rotación de inventario | Valor de lo que salió en 90 días, anualizado, entre el valor de las existencias (y los días de cobertura) | ≥ 4 veces al año | ≥ 2 |
| Nivel de servicio | Pedidos con fecha comprometida en el período que ya están completados | ≥ 95 % | ≥ 85 % |
| Cumplimiento de proveedores | Puntaje medio de la evaluación de proveedores (HU-29) | ≥ 90 % | ≥ 75 % |
| Producción a tiempo | Órdenes de producción cerradas en el período que se cerraron hasta su fecha de entrega | ≥ 90 % | ≥ 75 % |

API `GET /api/reportes/kpis` (`REPORTES_CONSULTAR`). Prueba: `KpiIntegrationTest`.
