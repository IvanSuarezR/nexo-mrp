# Cambios del 17 al 20/11/2026 — Sprint 3 completo

Todo el alcance que faltaba del semestre, desarrollado, probado y documentado. Ramas `feature/sp3-…` apiladas sobre
`staging-main` (cada una sale de la anterior, en este orden), fusionadas con el PR #28. **En producción desde el 20/11/2026**
(PR #29 y #31 hacia `main`, con la aprobación del Scrum Master): ver [En producción](#en-producción).

| # | Rama | Qué trae | Migraciones |
|---|---|---|---|
| 1 | `feature/sp3-integrar-pr-24-25` | PR #24 (filtros de las descargas del Kárdex y del MPS) y PR #25 (una sola regla de corrida vigente) | — |
| 2 | `feature/sp3-hu46-notificaciones-push` | Avisos push con Firebase (HU-46): backend, app y `google-services.json` | `V60` |
| 3 | `feature/sp3-hu30-33-ordenes-produccion` | Órdenes de producción, liberación, cierre y mermas (HU-30 a HU-33) | `V47`, `V58` |
| 4 | `feature/sp3-hu26-29-compras` | Órdenes de compra, aprobación, recepción y evaluación (HU-26 a HU-29); lotes (HU-14); inventario físico (HU-15) | `V50`, `V53`, `V55`, `V56` |
| 5 | `feature/sp3-hu09-33-39-bom-kpis` | Versiones de BOM (HU-09), KPIs (HU-39), librería de Python integrada (requisito 4) | `V57` |
| 6 | `feature/sp3-hu24-34-36-ia` | Servicio de IA en Python, pronóstico, parámetros, anomalías (HU-34 a HU-36) y simulación comparada (HU-24) | `V61`, `V63` |
| 7 | `feature/sp3-hu45-recepcion-movil` | App 1.3.0: recibir compras escaneando (HU-45); arreglos que salieron al probar en el teléfono | — |
| 8 | `feature/sp3-reportes-ia-e-idioma` | Búsqueda con IA ampliada; la web completa en inglés (requisito 5); documentación y datos de demostración | — |

Cada número de migración es el reservado para el integrante dueño de la HU (`docs/sprint-3/README.md`). En una base que ya
tiene `V60` aplicada, las de número menor entran fuera de orden: en local se usó `SPRING_FLYWAY_OUT_OF_ORDER=true`; en
producción todavía no hay ninguna aplicada, así que entran en orden.

## Documentos

Un documento por módulo en `docs/sprint-3/<modulo>/` (ver [README.md](README.md)), los capítulos 4, 6, 7, 8, 9, 10 y 11 del
manual, 16 temas nuevos del asistente de la web (`ayuda/web.json`) y 2 de la app (`guia.json`, copiada en `ayuda/movil.json`),
`AGENTS.md`, [tecnologias-y-servicios.md](../entregables/tecnologias-y-servicios.md) (Firebase, FastAPI, el diccionario de
inglés), la [ruta de presentación](../entregables/ruta-sprint-2-y-especial.md) con una sección del Sprint 3 y los
[datos de demostración](../sprint-especial/datos-de-demostracion.md).

## Fallos encontrados al mirar la pantalla y el teléfono

| Qué se veía | Arreglo |
|---|---|
| Al volver de recibir, la lista del celular no se actualizaba | `setState` devolvía un Future y Flutter, en depuración, no redibujaba: afectaba a todas las listas que se recargan |
| El aviso con la app abierta quedaba fijo tapando **Cerrar sesión** | `persist: false` |
| Selector de fecha y textos de accesibilidad del celular en inglés | Localización de Material en español de Bolivia |
| "25.018,9562" desbordaba la tarjeta de stock del inicio de la app | Se redondea a dos decimales y se achica si no cabe |
| "Critica" sin tilde; "0.2 unidades" en el aviso de stock bajo | Severidad con tilde en web y app; cifras bolivianas con la unidad del artículo |
| Lote y vencimiento pedidos en todos los artículos al recibir | La línea de la orden dice si el artículo se controla por lote; solo esos lo piden |
| El patrón "{0} de {1}" traducía datos ("Biblioteca of cinco repisas") | Los patrones demasiado generales no se usan |
| "mesas", "tornillos" en plural no encontraban nada en la búsqueda con IA | El texto de búsqueda va en singular |
| "a cuánto compramos el barniz" respondía con órdenes de compra | Precio va a proveedores; "compras" reales y "sugerencias del MRP" se distinguen |
| La prueba del menú no contaba los cuatro accesos nuevos | Actualizada |

## Verificación

| Qué | Resultado |
|---|---|
| Backend `./mvnw -B -ntp verify` | 354 pruebas, 0 fallos (5 omitidas: las de PostgreSQL, que necesitan una base) |
| Web `npm test`, `npm run lint`, `npm run build` | 289 pruebas en 46 archivos; lint y compilación de producción sin errores |
| App `flutter analyze`, `flutter test` | Sin observaciones; 39 pruebas |
| Servicio de IA `python -m unittest` | 8 pruebas |
| Librería de Python (`scripts/analitica`) | 45 pruebas |
| Búsqueda con IA, 57 frases reales (`frases_ia.py`) | Con el modelo (Groq) y con el intérprete local, entidad y filtros esperados tras los ajustes |
| Teléfono (TECNO, Android, contra el backend local) | Recepción en tres partes con lote, códigos ajenos, cantidad de más, lista vacía, modo oscuro; push de prueba, resumen de corrida y quiebre, con la app abierta y cerrada |
| Web en pantalla (local, Muebles Chiquitanos) | Órdenes de compra y de producción, lotes, inventario físico, simulación comparada, IA, indicadores, consultas agrupadas; toda la web en inglés y vuelta al español; 375 px |

## En producción

| Paso | Resultado |
|---|---|
| Migraciones en orden sobre un PostgreSQL vacío (antes de fusionar) | `V47` a `V63` aplicadas; las 4 pruebas `*PostgresIntegrationTest` con `ddl-auto=validate` pasan |
| Primer despliegue (PR #29, `b930921`) | Se detuvo en **Probar backend** sin publicar nada: 34 errores en `ReportIntegrationTest` por un enlace de recuperación que otra clase de prueba dejaba en la base compartida. El orden de las clases cambia de una máquina a otra: el CI del PR había pasado |
| Arreglo (PR #30 y #31, `7fc9c65`) | La prueba de la consola del Super Admin borra sus enlaces y la de reportes los quita antes de borrar usuarios. Suite completa en orden inverso: 354 pruebas sin fallos |
| Segundo despliegue | Todos los pasos en verde, también el del servicio de IA. Flyway aplicó las 10 migraciones (`V47` a `V63`) en Cloud SQL |
| Servicio de IA `nexomrp-ia` | Publicado; `GET /salud` responde 200 en 0,5 s; el backend lo usa con `ANALITICA_URL` |
| Avisos push | El backend arranca con `FCM_PROYECTO=grupo8-mrp-895d3`. Falta el permiso de envío de la cuenta de Cloud Run en ese proyecto ([deploy-gcp.md](../despliegue/deploy-gcp.md#servicio-de-ia-y-avisos-push-sprint-3)) |
| **Datos de demostración** | Las 8 empresas activas con datos del Sprint 3: órdenes de compra en cada estado, 4 órdenes de producción, lote del barniz por vencer, toma TI-2026-0001 abierta, versión 2 de una BOM en borrador. Avisos esperados: la IA da 403 fuera del plan Avanzado y liberar una orden sin material da 409 |
| **Recorrido de la web** | La primera vez no abrió el navegador: `ubuntu-latest` pasó a la 26.04 y Playwright 1.56.1 no instala Chromium en ella; el flujo quedó fijo en `ubuntu-24.04` (PR #32 y #33). Después: 25 cuentas, 0 problemas; ruta, 59 de 60 pasos (el de lotes buscaba "Vence" y la columna se ve "VENCE") |
| Detalles vistos en las capturas | "Agrupado por nombre almacén", "Resumen por nombre almacén · suma de Cantidad Disponible" y "1 proveedores evaluados con 1 órdenes": corregidos (PR #34 y #35) |
| Tercer despliegue | Se detuvo otra vez en **Probar backend**, sin publicar nada, por la misma causa de fondo: todos los contextos de prueba compartían la base en memoria, y cuatro clases (`MrpIntegrationTest`, `MrpPoliticaLoteIntegrationTest`, `MpsIntegrationTest`, `Sprint1BusinessFlowIntegrationTest`) dejaban artículos y saldos al terminar. Ahora cada contexto tiene su base y esas clases limpian al terminar. Un orden aleatorio mostró además que las pruebas de compras e IA contaban todos los avisos de la base y no solo los de sus cuentas: corregidas |

## Pendiente

- ~~Avisos push desde la nube~~ **Probados el 20/11 a las 14:44:** con la app 1.3.2 y Luis (Almacenero), producción registró el
  teléfono al iniciar sesión y el aviso de prueba llegó por Firebase con la app abierta (aviso con **Ver**) y cerrada (bandeja de
  Android, canal `nexomrp_alertas`, con la "N" en la barra de estado).
- **App 1.3.1 y 1.3.2:** líneas por semana con su fecha, confirmación antes de descartar lo anotado, ícono de los avisos y
  avisos para todas las cuentas: se encienden al iniciar sesión y están en los Ajustes de todos (`V65`).
- **App 1.3.3:** el aviso aparece en la bandeja también con la app abierta, se limpia al cerrar sesión, y el Super Admin
  recibe **Pago por verificar** y **Empresa nueva** (`V66`). Probado por rol en el teléfono
  ([hu45-46](movil/hu45-46-recepcion-y-push.md#app-133-el-aviso-con-la-app-abierta-el-super-admin-y-prueba-por-roles)).
- Mensajes armados por el servidor (errores de validación, respuestas del asistente) siguen en español con la web en inglés.
- Jira: mover las tarjetas SCRUM-140 a SCRUM-174 (el conector no tiene permiso desde aquí).
