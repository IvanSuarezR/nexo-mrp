# NexoMRP — Módulo de Reportes Avanzados (Sprint 2.5)

Este documento detalla la arquitectura, archivos y pasos necesarios para integrar o extraer **exclusivamente el módulo de Reportes Avanzados** desarrollado en la rama `bruno`, garantizando el aislamiento multi-tenant SaaS y evitando conflictos con otros dominios del sistema.

---

## 1. Alcance y Funcionalidades Implementadas

El módulo de Reportes Avanzados cubre los requerimientos analíticos del Sprint 2.5 y HU-38/40:

1. **Inventario Proyectado y Faltantes (HU-38 / HU-40)**:
   - Matriz de proyección de inventario basada en la última corrida MRP oficial completada o seleccionada.
   - Cálculo por período (necesidades brutas, recepciones programadas, inventario proyectado, necesidades netas y liberación de órdenes planificadas).
   - Detección de riesgo de quiebre frente al stock de seguridad y punto de reorden.
   - **Exportación en formatos estándar**:
     - **Excel (.xlsx)**: Generación con Apache POI (`poi-ooxml`), formateo de celdas, cabeceras estilizadas y semáforos de stock.
     - **PDF**: Generación con OpenPDF (`openpdf`), tablas limpias, paginación y cabeceras corporativas.
2. **Motor de Consultas Dinámicas QBE (Query By Example)**:
   - Endpoint de metadatos dinámicos por entidad (`/api/reportes/qbe/metadatos`).
   - Consultas con filtros combinados (campo, operador, valor, límite y ordenamiento) sobre:
     - `ARTICULOS`: Catálogo, clasificación ABC, origen y tipos.
     - `PEDIDOS`: Pedidos de clientes, clientes, fechas comprometidas y estados.
     - `ORDENES_MRP`: Órdenes planificadas de producción y compra de la corrida vigente (regla abajo).
   - **Aislamiento Multi-Tenant estricto**: Cada consulta incluye forzosamente `WHERE id_empresa = :tenantId`.
3. **Panel Analítico de Business Intelligence (BI)**:
   - Endpoint consolidado `/api/reportes/bi/dashboard`.
   - Tarjetas de KPIs en tiempo real:
     - Total de SKUs activos monitoreados.
     - Valor estimado total del inventario disponible.
     - Demanda agregada de clientes del mes.
     - Tasa de riesgo de quiebre de stock (porcentaje de ítems bajo stock de seguridad).
   - Gráficos dinámicos interactivos:
     - Distribución del catálogo por Clase ABC.
     - Existencias físicas distribuidas por Almacén.
     - Balance comparativo de Demanda vs MPS proyectado.
     - Top de faltantes críticos priorizados.
4. **Diseño de Interfaz**:
   - Vistas limpias y sobrias (sin emojis ni adornos visuales innecesarios).
   - Acceso enfocado en las 3 herramientas activas: *Inventario Proyectado*, *Consultas QBE* y *Panel Analítico BI*.

---

## 2. Inventario de Archivos Necesarios

Para incorporar únicamente la funcionalidad de reportes en otra rama o entorno, los siguientes archivos son los indispensables:

### A. Backend (Spring Boot 4 / Java 21)

| Archivo | Tipo | Descripción |
| :--- | :---: | :--- |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/ReportController.java` | **Código** | Endpoints REST públicos del módulo (`/api/reportes/*`). |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/ReportService.java` | **Código** | Lógica de negocio de inventario proyectado, exportación POI y PDF. |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/ReportDtos.java` | **Código** | DTOs y records inmutables de respuesta para inventario y exportaciones. |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/QbeReportService.java` | **Código** | Motor SQL dinámico y seguro parametrizado por tenant para QBE. |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/BiReportService.java` | **Código** | Agregaciones estadísticas, métricas y series para el dashboard BI. |
| `backend/src/main/java/bo/edu/uagrm/nexomrp/reports/AsistenteIaReportService.java` | **Código** | Servicio de soporte para consultas analíticas. |
| `backend/src/test/java/bo/edu/uagrm/nexomrp/reports/ReportIntegrationTest.java` | **Test** | Suite completa de 10 pruebas de integración de reportes (H2 / mock). |

#### Dependencias requeridas en `backend/pom.xml`:
Asegurarse de que `pom.xml` incluya las librerías de exportación:
```xml
<!-- Apache POI para exportación Excel (.xlsx) -->
<dependency>
    <groupId>org.apache.poi</groupId>
    <artifactId>poi-ooxml</artifactId>
    <version>5.4.1</version>
</dependency>

<!-- OpenPDF para exportación PDF -->
<dependency>
    <groupId>com.github.librepdf</groupId>
    <artifactId>openpdf</artifactId>
    <version>2.0.3</version>
</dependency>
```

#### Métodos de Repositorio Auxiliares:
Verificar que existan las consultas por empresa en:
- `backend/src/main/java/bo/edu/uagrm/nexomrp/inventory/StockRepository.java`:
  ```java
  @Query("SELECT s FROM Stock s JOIN FETCH s.articulo a JOIN FETCH s.almacen alm WHERE s.idEmpresa = :empresaId")
  List<Stock> findAllByEmpresaIdWithArticuloAndAlmacen(@Param("empresaId") Long empresaId);
  ```
- `backend/src/main/java/bo/edu/uagrm/nexomrp/catalog/ParametroPlanificacionRepository.java`:
  ```java
  @Query("SELECT p FROM ParametroPlanificacion p JOIN FETCH p.articulo a WHERE p.idEmpresa = :empresaId")
  List<ParametroPlanificacion> findAllByEmpresaIdWithArticulo(@Param("empresaId") Long empresaId);
  ```

---

### B. Frontend (Angular 22 / TypeScript / Tailwind)

| Archivo | Tipo | Descripción |
| :--- | :---: | :--- |
| `frontend/src/app/features/reportes/pages/informes.component.*` | **Página** | Encabezado y pestañas |
| `frontend/src/app/features/reportes/components/` | **Componentes** | Una carpeta por pestaña: `catalogo-reportes`, `consultas-qbe`, `tablero-bi`, `asistente-voz` |
| `frontend/src/app/features/reportes/services/qbe-estado.ts` | **Servicio** | Pestaña abierta y consulta activa, compartida por QBE y el tablero |
| `frontend/src/app/features/reportes/services/reportes.service.ts` | **Servicio** | Cliente HTTP que consume los endpoints `/api/reportes/*`. |
| `frontend/src/app/features/reportes/models/reportes.models.ts` | **Tipos** | Interfaces TypeScript para respuestas de QBE, BI e Inventario. |

#### Enrutamiento y Navegación:
- **`frontend/src/app/routes.ts`**:
  ```typescript
  {
    path: 'reportes',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/reportes/pages/informes.component').then((m) => m.InformesComponent),
  }
  ```
- **`frontend/src/app/layout/sidebar/sidebar-menu.ts`**:
  ```typescript
  {
    label: 'Reportes y BI',
    icon: 'chart-bar',
    route: '/reportes',
    permiso: 'REPORTES_VER'
  }
  ```

---

## 3. Guía Paso a Paso para Extraer / Integrar (Git)

Si otro desarrollador se encuentra en otra rama (ej. `integration/sprint2`, `staging-main` o `main`) y desea incorporar **únicamente** la funcionalidad de reportes sin hacer un merge completo de ramas, debe ejecutar:

### Paso 1: Actualizar referencias remotas
```bash
git fetch origin bruno
```

### Paso 2: Extraer de forma selectiva los archivos de reportes
```bash
# 1. Backend: Código de reportes
git checkout origin/bruno -- backend/src/main/java/bo/edu/uagrm/nexomrp/reports/
git checkout origin/bruno -- backend/src/test/java/bo/edu/uagrm/nexomrp/reports/ReportIntegrationTest.java

# 2. Frontend: Módulo completo de reportes
git checkout origin/bruno -- frontend/src/app/features/reportes/
```

### Paso 3: Validar la compilación y pruebas

**En Backend:**
```bash
cd backend
./mvnw -B -ntp test -Dtest=ReportIntegrationTest
```
*(Debe resultar en `Tests run: 10, Failures: 0, Errors: 0, BUILD SUCCESS`)*.

**En Frontend:**
```bash
cd frontend
npm test -- --run src/app/routes.spec.ts
```
*(Verifica que la ruta `/reportes` y los componentes asociados compilan y cargan limpiamente)*.

---

## 3.1 Consultas QBE en lenguaje natural con un modelo de lenguaje

`POST /api/reportes/qbe/interpretar` convierte una frase en la consulta estructurada del QBE
(entidad, filtros y orden). Funciona igual que los reportes a pedido de BoutiqueCruz:

1. **Modelo de lenguaje** (`QbeTraductorIa`), si hay `ASISTENTE_IA_ENDPOINT` y `ASISTENTE_IA_API_KEY`.
   Habla "chat completions" compatible con OpenAI (Groq, OpenAI o Azure; `ASISTENTE_IA_MODELO`,
   por defecto `openai/gpt-oss-120b`). La instrucción describe las entidades y sus campos (de
   `/qbe/metadatos`), cómo interpretar frases habladas ("qué me falta comprar", "pedidos atrasados"),
   los rangos de fecha ya calculados (esta semana, la próxima, este mes, el pasado: el modelo se
   equivocaba al calcularlos) y los nombres de los almacenes; el modelo responde solo un JSON, **nunca
   SQL**, con título y, si pide una cantidad exacta, `limite`. Cada filtro se valida contra los campos de la entidad: el operador debe
   corresponder al tipo, las opciones deben existir, los números y fechas deben poder leerse. Lo que no
   cumple se descarta; sin una entidad válida no hay consulta.
2. **Intérprete local** por palabras clave, si no hay clave, si el proveedor tarda más de 15 s o falla.
   Reconoce los almacenes y clientes reales de la empresa, "esta semana", "ayer", "atrasados",
   "cuánto hay de X", "quién me vende X" y "los 5...". Un `429` del proveedor se reintenta una vez si pide
   esperar hasta 6 s. Si el modelo responde `{"error": ...}`, la frase no tiene que ver con la fábrica y no se
   inventa una consulta. Si un filtro de la traducción no es válido, tampoco se usa: responde el intérprete
   local, porque sin ese criterio saldría un reporte más amplio con un título que promete otra cosa.

**Límite del proveedor.** La cuenta gratuita de Groq limita los tokens por minuto y por día, y cada frase gasta
unos 2.000. Con 35 frases seguidas responde `429` y pide esperar varios minutos (el registro del backend dice
cuántos segundos); mientras tanto contesta el intérprete local, sin la marca **Traducido con IA**. No hace falta
hacer nada: vuelve solo.

Entidades: artículos, existencias, pedidos, productos pedidos (`LINEAS_PEDIDO`), plan maestro, órdenes y
alertas de la corrida vigente (`ORDENES_MRP`, `EXCEPCIONES_MRP`), movimientos y proveedores. `CONTIENE` no distingue
mayúsculas ni tildes.

**Qué corrida cuentan `ORDENES_MRP` y `EXCEPCIONES_MRP`.** Solo la vigente, con la regla de
`MrpCorridaRepository.corridaVigente`: entre las corridas `COMPLETADA` de la empresa, la `OFICIAL` más reciente por
`fecha_ejecucion`; una `SIMULACION` solo cuenta si no hay ninguna oficial, y sin corridas no hay filas. No se expone la
corrida como columna ni como filtro: cada corrida repite casi las mismas órdenes, así que sumarlas nunca da un total con
sentido, y otra corrida se consulta en **Explorar corrida** (`GET /api/mrp/corridas/{id}/ordenes`).

`QbeReportService` resuelve la corrida con ese mismo método y la pasa como parámetro, así que no hay una segunda regla en SQL.
La usan, y por eso coinciden, Consultas QBE (pantalla y descarga), Tablero BI (grafica el resultado de la consulta), las
consultas guardadas (guardan los filtros, no las filas: al abrirlas ven la corrida del momento) y el asistente de reportes.
Los indicadores del tablero y el Catálogo de Reportes sin corrida elegida resuelven la misma con `corridaVigente`, y el
selector **Ejecución MRP** del Catálogo abre en la primera oficial por fecha.
`ReportIntegrationTest` lo comprueba con varias corridas (`testQbe…Corrida…`).

Hasta el 04/11 (PR #23) estas dos entidades juntaban todas las corridas, así que las pantallas de arriba mostraban totales
inflados. En la demostración local, Muebles Chiquitanos, con tres corridas: 1398 órdenes en vez de 466, 300 de compra en vez de
100 y 152.090,00 de cantidad en vez de 50.696,67. No hay nada que corregir en la base: ningún total se guarda, se calculan al
consultar. Quien exportó o anotó una cifra antes de esa fecha debe volver a sacarla.

La respuesta trae `motor` (`IA` o `LOCAL`, que la pantalla muestra como **Traducido con IA**) y
`entendido`: si la frase no se relaciona con ninguna entidad, la pantalla dice **No entendimos la
pregunta** con ejemplos y no consulta nada. La consulta final la ejecuta `QbeReportService` con SQL
parametrizado y el `id_empresa` del token, igual que una consulta armada a mano.

Otros endpoints:

| Endpoint | Uso |
|---|---|
| `POST /api/reportes/qbe/consultar` | Hasta 5000 filas: el tablero BI calcula sobre todas y las tablas de la pantalla muestran las primeras 100 |
| `GET /api/reportes/qbe/sugerencias` | Cinco preguntas de ejemplo con nombres reales (un almacén, el cliente con más pedidos, la semana actual) |
| `POST /api/reportes/qbe/exportar?formato=xlsx\|csv\|pdf` | Descarga hasta 5000 filas con los nombres legibles de cada campo y valor |
| `GET/POST/DELETE /api/reportes/qbe/consultas-guardadas` | Consultas guardadas por empresa (`V35`); la configuración guarda entidad, filtros y pregunta |

Al proveedor solo le llegan la frase, la descripción de las entidades y los nombres de los
almacenes. Pruebas: `QbeTraductorIaTest` (validación, respaldo y proveedor caído) y
`ReportIntegrationTest` (intérprete local, `entendido`, ejemplos, exportaciones y nombre obligatorio).

### 3.1.1 Búsqueda ampliada (Sprint 3, 20/11/2026)

Rama `feature/sp3-reportes-ia-e-idioma`. El modelo y el intérprete local entienden ahora muchas más preguntas:

| Qué | Ejemplos |
|---|---|
| **Entidades nuevas** | `ORDENES_COMPRA` ("órdenes de compra por aprobar", "qué compras están atrasadas", "cuánto gastamos en compras este mes"), `LINEAS_COMPRA` ("qué falta recibir de barniz", "compras de más de cien unidades"), `ORDENES_PRODUCCION` ("órdenes de producción en proceso", "qué producción está atrasada"), `LOTES` ("lotes por vencer", "qué lotes vencen el próximo mes") y `LISTA_MATERIALES` vigente ("qué lleva la silla", "en qué productos se usa el barniz"). Los campos `atrasada` y `porRecibir` se calculan en SQL como texto `'true'`/`'false'`, igual en PostgreSQL y H2 |
| **Agrupaciones** | "stock por almacén" (suma de la cantidad disponible), "cuántos pedidos hay por cliente" (conteo), "compras por proveedor" (suma del total), "total de salidas por almacén este mes". La consulta lleva `agrupacion` (`campo`, `tipo` CONTEO/SUMA/PROMEDIO y `metrica`); Consultas muestra el **Resumen por…** sobre la tabla con **Ver gráfico**, y el asistente lo dice en palabras ("6 grupos… los mayores: Almacén de Materia Prima (19.139,56)…") con una tabla corta |
| **Fechas** | mañana, este año, el año pasado, el próximo mes, los últimos/próximos N días, semanas o meses, "del 1 al 15 de diciembre", "desde el 3 de octubre", "antes del 20 de noviembre", "octubre de 2025", "15/11/2026". Al modelo se le dan esos rangos ya calculados |
| **Sinónimos y dictado** | bodega o depósito por almacén, kárdex, ingresos y egresos, encargos y ventas, agotados (stock en cero), "el proveedor más barato de…", "a cuánto compramos" (precio, no órdenes). Las cantidades dictadas pasan a cifras ("más de cien", "los diez"), pero no los nombres ("Base de cinco puntas") |
| **Singular** | El texto de búsqueda va en singular ("mesas" → "mesa"): como el filtro es CONTIENE, encuentra también el plural |

La validación de lo que propone el modelo sigue igual de estricta: una agrupación mal armada (agrupar por una cantidad, sumar un
texto) se descarta o queda en conteo, sin invalidar la consulta. Un título con fecha ISO se muestra como 19/11/2026.

**Frases reales probadas** (`scripts/verificacion/frases_ia.py`, 57 frases; `MODO=qbe` muestra qué motor respondió): con el
modelo (Groq, local) todas dieron la entidad y los filtros esperados tras los ajustes; con el intérprete local, sin clave, las
mismas 57, y las que fallaban al principio (precio frente a compras, "producción atrasada", "agotados", plural de "mesas")
quedaron como casos en `ReportIntegrationTest` y `QbeTraductorIaTest`. Groq gratuito responde `429` si se le pregunta seguido; en ese
momento contesta el intérprete local.

---

## 3.2 Asistente por voz y lectura en voz alta

- La pestaña **4. Asistente por voz** solo aparece si el plan incluye `REPORTES_IA` (Avanzado):
  `asistenteVozDisponible = auth.hasModule('REPORTES_IA')` en `informes.component.ts`. El backend
  (`AsistenteIaReportService`) vuelve a comprobar el plan.
- El asistente usa el mismo modelo: la frase se convierte en una consulta y **responde con el reporte**
  (`responderConConsulta`): cuántos hay, cuánto suman, con qué criterios y una tabla con los nombres legibles;
  `metadata.consulta` permite **Ver y exportar en Consultas**. Si pregunta por un cálculo general, el modelo
  responde un indicador (`VALOR_INVENTARIO`, `QUIEBRES_STOCK`, `RESUMEN`). Sin pregunta (al abrir) no se llama al
  modelo. Sin modelo, palabras clave y el intérprete local. El texto del servidor se escapa antes de mostrar
  negritas (`mensajeAsistenteHtml`).
- Batería de 35 frases: `scripts/verificacion/frases_ia.py` (04/11: las 35 con el modelo, sin errores): "¿qué me falta
  comprar esta semana?", "qué tengo que pedirle a los proveedores", "cuánto hay de barniz", "nos queda pino", "qué se está
  acabando", "qué pedidos están atrasados", "muéstrame los pedidos del mes pasado", "quién me pidió mesas", "qué vamos a
  producir la próxima semana", "los 5 artículos que más tardan en llegar", "los materiales más importantes", "quién me
  vende pino", "a cuánto compramos el barniz", "qué entró ayer", "qué alertas dejó el MRP", "cuánto vale mi inventario",
  "cuánta plata tengo metida en existencias", "qué me va a faltar", "cómo vamos" y "cuál es la capital de Francia"
  (responde que no entendió).
- **Leer en voz alta** (interruptor arriba a la derecha) viene **apagado**; la preferencia se guarda
  en `localStorage` (`nexomrp.reportes.leerEnVozAlta`) de cada navegador. Encendido, cada
  respuesta se lee con `speechSynthesis`; al apagarlo o al salir de la página se cancela.
  **Escuchar** lee una respuesta a pedido.
- El reconocimiento de voz (botón **Hablar** y **Dictar por voz** del QBE) usa el del navegador:
  Chrome o Edge.

## 3.3 Filtros del catálogo de reportes

Cada filtro tiene su título arriba y la fila usa `items-end` para que los controles terminen a la
misma altura (`h-[2.2rem]`). Las listas usan `class="w-full ..."`, no `styleClass`, que PrimeNG 22
ignora en `p-select`. El filtro **Quiebres críticos › Mostrar solo quiebres** del inventario
proyectado tiene su propia columna y su texto (`<label for>`) activa el interruptor.

## 3.4 Valor del inventario

El catálogo ABC, la curva de Pareto, el KPI `VALOR_INVENTARIO` del tablero BI y el asistente salen de una
sola cuenta, en `ValoracionInventarioService` (el costo unitario, en `costos/CostoUnitarioService`). Antes cada uno tenía la suya, y ninguna era un costo: el
catálogo y el Pareto usaban `articulo.consumo_anual` como si fuera el costo unitario (consumo por existencias
daba miles de millones) y el BI, un valor fijo por clase ABC (150, 50 o 15) en "USD".

- **Costo unitario** (`CalculadoraCostoUnitario`, sin base de datos): lo `COMPRADO` usa el precio del proveedor
  predeterminado o, sin uno, el promedio; un proveedor inactivo solo cuenta si no hay otro. Lo `FABRICADO` y lo
  `FANTASMA` suman los materiales de la BOM `ACTIVO` con su merma. Cada origen usa el otro dato como respaldo.
- **Sin costo:** un artículo sin datos, o fabricado con un componente sin costo, da `null` en `costoUnitario` y
  `valorTotalEstimado` (la pantalla muestra "—"), y no se estima con lo que haya: daría un valor menor al real
  sin que nadie lo note. `articulosSinCosto` cuenta los que tienen existencias, y la pantalla y el asistente
  los avisan.
- **Un precio en cero** es un precio sin registrar: `articulo_proveedor.precio_unitario` queda así si no se llena.
- **Total:** existencias por costo de los artículos activos, redondeado por fila, para que la columna del
  archivo exportado sume lo mismo que el `capitalTotalInventario`. Las exportaciones respetan `soloActivos`.
- **Moneda:** `parametro_sistema.moneda`, en `moneda` del Pareto, la `unidad` del KPI, los encabezados del Excel
  y el PDF y la voz del asistente. Los precios no se convierten si la empresa cambia de moneda.
- **Límites:** es costo de materiales a precio vigente, no un costo contable (sin mano de obra, gastos de
  fabricación ni costo histórico de lo comprado).
- **Clase ABC:** `CatalogService` clasifica por consumo anual por costo (`CostoUnitarioService`), porque la HU-06
  pide el impacto económico. Lo que no tiene costo queda en clase C y `X-ABC-Sin-Costo` lo cuenta; sin ningún
  precio registrado clasifica por unidades (`X-ABC-Criterio: UNIDADES`). La clase mide el consumo del año y este
  panel, lo que hay hoy en almacén: no tienen por qué coincidir.

Pruebas: `CalculadoraCostoUnitarioTest` (reglas), `ReportIntegrationTest` (API, moneda y exportación sin costo) y
`AbcPorValorIntegrationTest` (clase ABC por valor y sus casos sin precio).

Al revisar esto se encontró que los botones de descarga de la web fallaban, y el recorrido no lo notaba porque
llamaba a la API directamente con los nombres correctos; ahora pulsa los botones:

| Falla | Causa | Corrección |
|---|---|---|
| Excel y PDF de Catálogo, Kárdex, MPS y Pedidos daban 400 | La web mandaba `codigo`; la API pide `codigoReporte` | La web manda `codigoReporte` |
| El filtro Clase ABC del catálogo no filtraba, en pantalla ni al exportar | La web mandaba `claseAbc`; la API pide `clasificacionAbc` | La web manda `clasificacionAbc` |
| PDF de Inventario Proyectado y Faltantes daban 500 con cantidades con decimales | `setScale` sin modo de redondeo | `RoundingMode.HALF_UP` |
| El Kárdex exportado no traía datos | La web lo llama `KARDEX_MOVIMIENTOS` y la exportación solo conocía `KARDEX_VALORIZADO` | Acepta los dos |
| Faltantes Críticos descargaba el inventario si el interruptor estaba apagado | Miraba el interruptor, no el reporte elegido | Mira también el reporte |
| Las exportaciones ignoraban Solo Artículos Activos y el año del plan maestro | No leían esos filtros | Los leen |
| Las descargas de Kárdex y MPS ignoraban el almacén y el artículo | Excel y PDF pasaban `null` en esos filtros, aunque `GET /api/reportes/catalogo` los ofrece | Los leen, en un solo lugar para los dos formatos. Un filtro que no es número responde 400, también `anio`, que daba 500 |

Comprobado el 04/11 en local, con la carga de demostración de Muebles Chiquitanos, leyendo los archivos por dentro:

| Descarga en Excel y PDF | Antes | Ahora, igual que la consulta |
|---|---|---|
| Kárdex con `almacenId` del Showroom Equipetrol | 1372 filas, de 6 almacenes | 50 |
| Kárdex con `articuloId` de `PT-MES-001` | 1372 filas | 29 |
| Kárdex con los dos filtros | 1372 filas | 10 |
| MPS de 2026 con `articuloId` de `PT-BIB-001` | 462 filas, de 22 artículos | 21 |

Un almacén de otra empresa no trae filas: la consulta siempre filtra por la empresa del token. Pruebas en
`ReportIntegrationTest` (`testExportarKardexRespetaAlmacenYArticulo`, `testExportarMpsRespetaElArticulo` y las que le siguen).

**Estos dos filtros solo se piden por la API.** La pantalla de Reportes no tiene selector de almacén ni de artículo: en Kárdex
ofrece tipo y fechas, y en MPS el año. Por eso lo que se baja con los botones **Excel** y **PDF** no cambió.

## 4. Notas de Seguridad y Multi-Tenant

- Todos los endpoints de `/api/reportes/**` requieren autenticación JWT (`Bearer <token>`).
- Las consultas extraen automáticamente el tenant activo mediante `TenantContext.get()` resuelto por `TenantInterceptor`.
- Ninguna empresa puede ver inventario proyectado, pedidos ni estadísticas de otra empresa.

---

## 5. Reportes de la plataforma (Super Admin)

Criterio de la HU-51: el Super Admin consulta reportes generales del SaaS (empresas, planes,
suscripciones y estadísticas globales), exclusivos de su nivel y exportables a Excel y PDF.

| Endpoint | Uso |
|---|---|
| `GET /api/saas/superadmin/reporte?plan=&estado=&texto=` | Indicadores: empresas, suscripciones activas, usuarios, artículos, ingreso mensual estimado (USD; las anuales cuentan 1/12), vencen en 30 días, registradas en 30 días, empresas por plan y por estado |
| `GET /api/saas/superadmin/reporte/export?formato=xlsx\|pdf&plan=&estado=&texto=` | Excel (hojas *Resumen* y *Empresas*) o PDF con los mismos filtros |

- Solo `SUPER_ADMIN` (`@PreAuthorize`); un Admin de empresa recibe 403.
- El texto busca en la razón social, el NIT y la ciudad.
- Pantalla: **Consola global de empresas** (`/saas-admin/tenants`): filtros, indicadores con barras por
  plan y por estado, y botones *Exportar Excel* / *Exportar PDF*. La tabla aplica los mismos filtros.
- Pruebas: `ReportePlataformaIntegrationTest` (indicadores y filtros, exportación filtrada a Excel y PDF,
  acceso exclusivo) y `tenants-dashboard.spec.ts`.

