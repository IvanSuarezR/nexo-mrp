# Sprint 3 — Cierre del alcance del proyecto

Tres semanas. Este sprint toma **todo lo que falta del Product Backlog** (§10.1.7 del documento del grupo): los módulos
planificados para el Sprint 3 (5 Compras, 6 Órdenes de producción, 8 IA), los del Sprint 4 (9 Reportes y 12 App móvil),
las historias que quedaron atrás y los dos pendientes del Sprint Especial. Al terminarlo no queda nada del alcance del semestre.

## Estado al 20/11/2026

**Todo el alcance está desarrollado**, probado y documentado en ramas `feature/sp3-…` apiladas (cada una sale de la anterior),
con PR hacia `staging-main`. Detalle, verificación y pendientes en [cambios-2026-11-20-sprint-3.md](cambios-2026-11-20-sprint-3.md).

| Módulo | Documento |
|---|---|
| Compras (HU-26 a HU-29) | [compras/hu26-29-ordenes-de-compra.md](compras/hu26-29-ordenes-de-compra.md) |
| Producción (HU-30 a HU-33) | [produccion/hu30-33-ordenes-de-produccion.md](produccion/hu30-33-ordenes-de-produccion.md) |
| Lotes e inventario físico (HU-14, HU-15) | [inventario/hu14-15-lotes-e-inventario-fisico.md](inventario/hu14-15-lotes-e-inventario-fisico.md) |
| Versiones de BOM y KPIs (HU-09, HU-39) | [bom-y-kpis/hu09-39-versiones-de-bom-y-kpis.md](bom-y-kpis/hu09-39-versiones-de-bom-y-kpis.md) |
| IA y simulación (HU-24, HU-34 a HU-36) | [ia/hu24-34-36-ia-y-simulacion.md](ia/hu24-34-36-ia-y-simulacion.md) |
| Celular: recepción y push (HU-45, HU-46) | [movil/hu45-46-recepcion-y-push.md](movil/hu45-46-recepcion-y-push.md) |
| Librería de Python (requisito 4) | [../sprint-especial/reportes/libreria-python-analitica.md](../sprint-especial/reportes/libreria-python-analitica.md) |
| Inglés en toda la web (requisito 5) | [idioma/requisito-5-ingles.md](idioma/requisito-5-ingles.md) |
| Búsqueda con IA ampliada | [reportes-avanzados-qbe-bi.md, 3.1.1](../sprint-especial/reportes/reportes-avanzados-qbe-bi.md#311-búsqueda-ampliada-sprint-3-20112026) |

## Qué faltaba al empezar

Comprobado en el código el 17/11/2026.

| Estado | HU |
|---|---|
| Hecho en sprints anteriores | 01–08, 10–13, 16–23, 25, 37, 38, 40, 42 |
| Hecho con el Sprint Especial | 41 (como HU-50, bitácora), 43 y 44 (como HU-54, app móvil), 47 (como HU-53, respaldos) |
| Parcial | 24: existe la corrida de tipo Simulación, pero no compara escenarios |
| **Falta** | 09, 14, 15, 24, 26–36, 39, 45, 46 |
| **Falta del Sprint Especial** | Librería de Python del requisito 4 (hecha, sin integrar) e idioma del requisito 5 (unos 104 de 740 textos) |

Fuera de alcance, según el documento: Módulo 7 (CRP) y Módulo 11 (Integración).

## Reparto

Cada integrante sigue los módulos que ya conoce. Los puntos (PHU) son una **estimación preliminar**: la definitiva sale del
Planning Poker, como en el Sprint 1.

| Integrante | Rol Scrum | HU del Sprint 3 | PHU |
|---|---|---|---:|
| Suarez Rosales Ivan Joel | Scrum Master | 30, 31, 32 — Órdenes de producción | 18 |
| Martinez Bonilla Daniel Efrain | Developer | 26, 28 — Órdenes de compra y aprobación; idioma (requisito 5) | 16 |
| Huarachi Layme Eva Maribel | Developer | 27, 29 — Recepción y evaluación de proveedores; 14, 15 — Lotes e inventario físico | 18 |
| Hidalgo Bruno Rodrigo Alberto | Developer | 09 — Versionado de BOM; 33 — Consumo real y mermas; 39 — Tablero de KPIs; librería de Python | 17 |
| Pizarro Limpias Carlos | Developer | 45, 46 — App: recepción y notificaciones push; 35 — Parámetros con IA; 24 — Simulación | 18 |
| Yavita Cardozo Jose Daniel | Product Owner | 34, 36 — Pronóstico y anomalías con IA (servicio de Python) | 13 |
| **Total** | | **20 entregables** | **100** |

Por qué así:

- **Martinez** hizo Proveedores (HU-25) y Kárdex (HU-12): sigue con las compras, que parten de los proveedores. También
  completa el idioma, porque Personalización (HU-52) era suya.
- **Eva** hizo Almacenes y Movimientos (HU-10, HU-11): la recepción, los lotes y el inventario físico mueven esos mismos saldos.
  La evaluación de proveedores (HU-29) se calcula con sus recepciones.
- **Bruno** hizo BOM (HU-07, HU-08) y Reportes (HU-51): versiona la BOM, compara el consumo real contra ella y arma los KPIs y la
  librería de Python, que salen de los reportes.
- **Pizarro** hizo la app (HU-54) y Artículos (HU-05, HU-06): lleva la recepción y las alertas al celular, y recomienda los
  parámetros de cada artículo.
- **Yavita** hizo Pedidos y Plan Maestro (HU-16, HU-17): el pronóstico alimenta su MPS. Monta el servicio de Python que usan las
  tres HU de IA. Tiene menos puntos porque además es Product Owner.
- **Ivan** hizo la seguridad y la integración de los sprints: lleva Producción, que toca inventario, BOM y MRP a la vez.

## Historias y tareas

Cada HU termina con sus pruebas, su capítulo del manual (`docs/manual-usuario/`), su tema del asistente
(`backend/src/main/resources/ayuda/web.json` y, si existe en el celular, `mobile/assets/guia.json`) y su documento en
`docs/sprint-3/<modulo>/`. Las tareas siguen la numeración del Sprint 1: `Sp3-xx`.

### Ivan — Módulo 6, Órdenes de producción

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-30 Generación de órdenes de producción | Alta | 5 | Sp3-01 modelo y migración `orden_produccion`; Sp3-02 convertir órdenes planificadas de producción (hoy solo se liberan); Sp3-03 pantalla **Órdenes de producción** |
| HU-31 Liberación con disponibilidad | Alta | 5 | Sp3-04 verificar existencias de cada componente según la BOM vigente; Sp3-05 liberar o mostrar qué falta |
| HU-32 Cierre con consumo automático | Alta | 8 | Sp3-06 salida de componentes y entrada del terminado en una sola transacción; Sp3-07 cierre parcial y anulación; Sp3-08 Kárdex con el origen |

### Martinez — Módulo 5, Compras

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-26 Generación de órdenes de compra | Alta | 8 | Sp3-09 modelo y migración `orden_compra` y sus líneas; Sp3-10 convertir órdenes planificadas agrupadas por proveedor, con su precio; Sp3-11 pantalla **Órdenes de compra**; Sp3-12 PDF de la orden |
| HU-28 Aprobación de compras | Media | 5 | Sp3-13 estados borrador, por aprobar, aprobada y rechazada, con motivo; Sp3-14 permiso de aprobador y alerta |
| Idioma (requisito 5) | — | 3 | Sp3-15 traducir al inglés los textos que faltan, empezando por los módulos de este sprint |

### Eva — Módulos 2 y 5, Inventario y recepción

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-27 Recepción de órdenes de compra | Alta | 5 | Sp3-16 recepción total o parcial, que crea la entrada al almacén; Sp3-17 estado de la orden según lo recibido |
| HU-29 Evaluación de proveedores | Baja | 3 | Sp3-18 puntaje por cumplimiento de fecha y cantidad, en la ficha del proveedor |
| HU-14 Lotes y vencimientos | Media | 5 | Sp3-19 lote y vencimiento en entradas y saldos; Sp3-20 salida por el lote que vence primero; Sp3-21 alerta de vencimiento |
| HU-15 Inventario físico y conciliación | Media | 5 | Sp3-22 toma de inventario por almacén; Sp3-23 diferencias y ajuste aprobado |

### Bruno — Módulos 1 y 9, BOM y reportes

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-09 Versionado de BOM | Media | 5 | Sp3-24 versión con fechas de vigencia; Sp3-25 el MRP y la producción usan la versión vigente |
| HU-33 Consumo real y mermas | Media | 5 | Sp3-26 registrar el consumo real de una orden de producción; Sp3-27 reporte de merma real contra la teórica |
| HU-39 Tablero de KPIs | Media | 5 | Sp3-28 rotación de inventario, nivel de servicio y cumplimiento de proveedores en el Tablero BI |
| Librería de Python (requisito 4) | — | 2 | Sp3-29 integrar `scripts/analitica/` y que use la última corrida oficial, no la última completada |

### Pizarro — Módulos 12, 8 y 4, App, IA y simulación

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-45 App: recepción de compras | Alta | 3 | Sp3-30 recibir una orden de compra desde el celular, escaneando el artículo |
| HU-46 App: notificaciones push | Media | 5 | Sp3-31 Firebase Cloud Messaging en la app y en el backend; Sp3-32 envío de quiebres y excepciones del MRP |
| HU-35 Parámetros recomendados con IA | Media | 5 | Sp3-33 stock de seguridad y lote sugeridos con el historial de consumo, usando el servicio de Yavita; Sp3-34 aceptar o descartar la sugerencia |
| HU-24 Simulación de escenarios | Baja | 5 | Sp3-35 comparar una simulación con la corrida oficial: órdenes, faltantes y costo |

### Yavita — Módulo 8, Inteligencia artificial

| HU | Prioridad | PHU | Tareas |
|---|---|---:|---|
| HU-34 Pronóstico de demanda con IA | Alta | 8 | Sp3-36 servicio de Python (FastAPI) desplegado en Cloud Run; Sp3-37 pronóstico por producto y semana con el historial de pedidos; Sp3-38 llevarlo al MPS como propuesta |
| HU-36 Detección de anomalías | Media | 5 | Sp3-39 consumos y plazos de proveedores fuera de lo normal, como alerta |

## Orden y dependencias

```text
Semana 1  HU-26 compras · HU-30 producción · HU-14 lotes · HU-09 versiones · servicio de Python (HU-34)
Semana 2  HU-27 recepción · HU-28 aprobación · HU-31 y HU-32 producción · HU-34 pronóstico · HU-15 inventario físico
Semana 3  HU-45 y HU-46 app · HU-29 evaluación · HU-33 mermas · HU-35 y HU-36 IA · HU-39 KPIs · HU-24 · ruta y manual
```

- HU-27 necesita HU-26; HU-45 y HU-29 necesitan HU-27.
- HU-31, HU-32 y HU-33 necesitan HU-30; HU-33 usa la versión vigente de HU-09.
- HU-35 y HU-36 usan el servicio de HU-34. HU-39 mide con los datos de HU-27 y HU-32.

## Reglas para no chocar

- **Ramas:** `feature/sp3-huXX-descripcion`, con PR hacia `staging-main` y revisión de otro integrante.
- **Migraciones reservadas**, para que dos personas no usen el mismo número: Ivan `V47`–`V49`, Martinez `V50`–`V52`,
  Eva `V53`–`V56`, Bruno `V57`–`V59`, Pizarro `V60`–`V62`, Yavita `V63`–`V64`. Nunca edites una migración ya aplicada.
  Después de desplegar `V63`, lo nuevo usa el número siguiente al último aplicado (`V65`, avisos para todos los roles; `V66`, avisos del Super Admin): una
  versión menor que la última aplicada en producción no entra.
- **Permisos y menú** por permiso, no por rol fijo (`AGENTS.md`). Un módulo nuevo se agrega a los planes con una migración
  propia; `V45`, que definió los módulos de cada plan, no se edita.
- **Cupo de GitHub Actions:** el plan Free da unos 2000 minutos al mes, y cada corrida del CI gasta de 10 a 18. Corre las
  pruebas en tu equipo antes de subir, y no subas cada cambio pequeño a un PR abierto
  ([deploy-gcp.md](../despliegue/deploy-gcp.md#cupo-de-github-actions)).
- **Antes de pedir revisión:** `./mvnw verify`, `npm test`, `npm run build` y, si tocas la app, `flutter test`. Mira la pantalla
  en claro y oscuro, a 375 y 1280 px.

## Jira

[jira-sprint-3.csv](jira-sprint-3.csv) trae las 20 historias y sus 39 subtareas para el importador CSV de Jira. Se genera con
`python docs/sprint-3/jira_csv.py`; si cambia el reparto, cámbialo en ese script y vuelve a generarlo.

## Pendientes heredados para revisar

| Qué | Para quién | Por qué |
|---|---|---|
| PR #24, filtros de las descargas del Kárdex y del MPS | Martinez | Hizo el Kárdex (HU-12) |
| PR #25, una sola regla de corrida vigente en Consultas | Bruno | Hizo Reportes (HU-51) |
| Rama `claude/wonderful-liskov-32697f`, librería de Python | Bruno | Hoy solo existe en la PC de Ivan: hay que subirla a GitHub |
