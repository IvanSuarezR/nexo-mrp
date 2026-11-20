# 10. Reportes

**Informes › Reportes** (planes Intermedio o Avanzado, con permiso de consultar reportes) tiene
cuatro niveles en pestañas: **1. Catálogo de Reportes**, **2. Consultas QBE**, **3. Tablero BI** y,
con el plan Avanzado, **4. Asistente por voz**.

## 10.1 Catálogo de reportes

Reportes definidos, cada uno con sus filtros:

| Reporte | Para qué sirve |
|---|---|
| Inventario Proyectado MRP | Evolución semana a semana del inventario de una corrida MRP |
| Faltantes Críticos & Quiebres | Qué artículos se quedarían sin stock, en qué semana, cuánto falta y si se compra o se fabrica |
| Catálogo de Artículos Valorizado ABC | Artículos con su clase ABC y su valor |
| Kárdex de Movimientos | Entradas, salidas y ajustes con su trazabilidad |
| Programa Maestro de Producción (MPS) | El plan maestro y su cumplimiento |
| Cartera de Pedidos de Clientes | Los compromisos con los clientes y su estado |

1. Elige el reporte.
2. Ajusta los filtros (por ejemplo, la **Ejecución MRP**, la **Clase ABC** o un texto en **Buscar
   SKU / nombre**) y pulsa **Consultar**. En el inventario proyectado, el interruptor **Quiebres
   críticos › Mostrar solo quiebres** deja solo los artículos que se quedarían sin stock.
3. Descarga el resultado con **Excel** o **PDF**.

> Los reportes del MRP necesitan al menos una corrida completada ([9.2](09-mrp.md#92-ejecutar-el-mrp)).

**De dónde sale el valor del inventario**

**Catálogo de Artículos Valorizado ABC**, su **Capital Total** y la pregunta "¿cuál es el valor del
inventario?" del asistente hacen la misma cuenta, en la moneda de **Administración › Parámetros**:

- **Lo comprado** vale el precio de su proveedor predeterminado o, si no hay uno, el promedio de sus
  proveedores. Un proveedor dado de baja solo cuenta si el artículo no tiene otro.
- **Lo fabricado** vale lo que cuestan los materiales de su estructura (BOM) activa, con su merma. No
  incluye mano de obra ni gastos de fabricación, que el sistema no registra.
- **Valor Estimado** es existencias por costo, y **Capital Total** suma los artículos activos.
- Un artículo sin datos, o fabricado con un componente sin precio, muestra **—** y no suma; un aviso dice
  cuántos están así con existencias. Registra su precio en
  [Compras › Proveedores](06-catalogo-y-compras.md#63-proveedores) o su estructura en **Productos y BOM ›
  Estructuras (BOM)**.
- Si ningún artículo tiene valor todavía, **Top Artículos con Mayor Capital Retenido** lo dice y, a quien
  puede editar proveedores, le ofrece **Registrar precios**.
- Los precios se usan tal como están registrados: cambiar la moneda en **Parámetros** no los convierte.

La clase ABC mide lo que se consume al año (consumo anual por costo), no lo que hay hoy en almacén: un
artículo de clase B o C con muchas existencias puede retener mucho capital, y eso es lo que muestra este panel.

## 10.2 Consultas QBE

QBE (consulta por ejemplo) arma una consulta a partir de lo que quieres ver, dicho con tus palabras.
Sirve para artículos, existencias por almacén, pedidos y los productos que pidió cada cliente, plan
maestro, órdenes y alertas del MRP, movimientos de inventario, proveedores, órdenes de compra y lo que
falta recibir, órdenes de producción, lotes y vencimientos, y la lista de materiales vigente (qué lleva
un producto y en qué productos se usa un material).

Las órdenes y las alertas son siempre las de la **última corrida oficial completada**, la que el
Catálogo de Reportes abre de entrada. Una simulación solo cuenta mientras la empresa no tenga ninguna
corrida oficial. El **Tablero BI** grafica ese mismo resultado y una consulta guardada toma la corrida
del momento en que la abres. Para ver las órdenes de una corrida anterior o de una simulación, ábrela en
**Motor MRP › Ejecución MRP › Explorar corrida**.

1. Abre **2. Consultas QBE**.
2. Escribe lo que buscas y pulsa **Consultar**, por ejemplo "qué pedidos hay que entregar en
   noviembre" o "materias primas compradas que tardan más de una semana en llegar". También puedes
   pulsar uno de los **Ejemplos** (usan los nombres reales de tu empresa) o el micrófono **Dictar por
   voz** (en Chrome o Edge) y decirlo. Entiende fechas como "mañana", "los últimos 30 días", "el próximo
   mes", "del 1 al 15 de diciembre" o "desde el 3 de octubre", y cantidades dichas ("más de cien").
3. Revisa **Así lo entendimos**: la entidad consultada y cada criterio en palabras ("Fecha
   Comprometida entre 01/11/2026 y 30/11/2026"). Con la marca **Traducido con IA**, la frase la
   interpretó un modelo de lenguaje; sin ella, el intérprete por palabras clave de NexoMRP. Quita un
   criterio con su ✕.
4. Si pides un total "por" algo ("stock por almacén", "cuántos pedidos hay por cliente", "compras por
   proveedor"), arriba de la tabla aparece el **Resumen por…** con los registros y el total de cada
   grupo, de mayor a menor. **Ver gráfico** lo abre en el **Tablero BI**.
5. Si la pregunta no se relaciona con nada que NexoMRP consulte, aparece **No entendimos la
   pregunta** con ejemplos que sí funcionan; no se muestra un resultado inventado.
6. Para afinar, pulsa **Ajustar Filtros Manualmente**: elige la entidad, agrega condiciones
   (contiene, igual a, diferente de, mayor que, menor que) y pulsa **Consultar**.
7. Descarga el resultado con **Descargar › Excel**, **CSV** o **PDF**, o pulsa **Visualizar en
   Tablero BI** para graficarlo. La tabla muestra los primeros 100 registros; la descarga trae hasta
   5000.

**Guardar una consulta para usarla otra vez**

1. Con el resultado a la vista, pulsa **Guardar consulta**, escribe un nombre y pulsa **Guardar**.
2. La consulta aparece en **Mis consultas**, arriba de la pestaña, para todos los usuarios de la
   empresa. Púlsala para aplicarla de nuevo con los datos del momento.
3. Para borrarla, pulsa el ícono de papelera y confirma con **Borrar**.

## 10.3 Tablero BI

Arriba, **Indicadores clave** resume los últimos 90 días con un semáforo (*En meta*, *Por debajo*,
*Lejos de la meta*): **Rotación de inventario** (cuántas veces al año sale lo que hay; meta 4),
**Nivel de servicio** (pedidos completados a tiempo; meta 95 %), **Cumplimiento de proveedores**
(puntaje de la evaluación de proveedores; meta 90 %) y **Producción a tiempo** (órdenes de producción
cerradas hasta su fecha; meta 90 %). Cada uno dice cómo se calculó. **Actualizar indicadores** los
vuelve a calcular.

**3. Tablero BI** grafica la consulta activa, hasta 5000 filas: registros analizados, total de la
métrica, promedio por grupo y categoría predominante. Elige el **Tipo de Visualización** (barras,
circular o tendencia). Se grafican las 30 categorías mayores; los totales cuentan todas.
**Editar Filtros en QBE** vuelve a la consulta y **Actualizar BI** recalcula.

## 10.4 Asistente por voz (plan Avanzado)

Pregunta como le preguntarías a tu equipo: el asistente entiende lenguaje natural, con un modelo de IA
que solo traduce tu frase a una consulta sobre los datos de tu empresa.

1. Abre **4. Asistente por voz**. Al entrar muestra un resumen de la empresa y ejemplos.
2. Pulsa **Hablar** y haz tu pregunta en voz alta (Chrome o Edge), o escríbela y pulsa
   **Preguntar**. También puedes pulsar uno de los ejemplos.
3. La respuesta llega en texto (cuántos hay, cuánto suman y con qué criterios) y con una tabla. **Ver y
   exportar en Consultas** lleva esa misma consulta a **2. Consultas QBE**, para verla completa, graficarla
   o descargarla. **Escuchar** lee la respuesta en voz alta.
4. Para que el asistente lea cada respuesta sin tener que pulsar **Escuchar**, activa **Leer en voz
   alta** (arriba a la derecha). Viene apagado; tu navegador recuerda lo que elijas y al apagarlo se
   calla lo que estaba leyendo.

Ejemplos que entiende: "¿Qué me falta comprar esta semana?", "¿Cuánto hay de barniz?", "¿Qué pedidos
están atrasados?", "¿Quién me pidió mesas?", "¿Quién me vende pino?", "¿Qué vamos a producir la próxima
semana?", "Los 5 artículos que más tardan en llegar", "¿Qué entró ayer al almacén?", "¿Qué alertas dejó el
MRP?", "¿Cuánto vale mi inventario?", "¿Qué me va a faltar en las próximas semanas?", "Stock por almacén",
"¿Qué compras están atrasadas?", "¿Qué falta recibir de barniz?", "¿Qué lleva la silla?" y "Lotes por
vencer". Si pides un total por algo, te dice cuántos grupos hay y los mayores. Si la pregunta no tiene que
ver con tu fábrica, te lo dice en vez de inventar un resultado.

Si el modelo de IA no está disponible, responde el intérprete por palabras clave de NexoMRP, con las
preguntas más comunes.

## 10.5 Inteligencia artificial

**Reportes › Inteligencia artificial** pronostica la demanda, recomienda parámetros de planificación y
detecta lo que se sale de lo normal. Debajo del título dice qué lo calculó: el **Servicio de IA (Python)**
o, si no está disponible, el **Cálculo local del servidor**, que da lo mismo.

**Pronóstico de demanda**

1. Elige el **Producto** (los productos terminados con pedidos en las últimas 26 semanas) y cuántas
   **Semanas** pronosticar (4, 8 o 12).
2. El gráfico muestra en gris los pedidos de cada semana y en punteado el pronóstico, con la banda en la
   que cae 8 de cada 10 semanas; la tabla da el pronóstico, el mínimo y el máximo de cada semana.
3. **Llevar al plan maestro** (con permiso para editar el MPS) copia el pronóstico a la columna
   **Pronóstico** de esas semanas en **Demanda y MPS**, como propuesta. Los pedidos firmes no cambian.

**Parámetros sugeridos**

1. Pulsa **Calcular sugerencias**: con el consumo de las últimas 26 semanas, el plazo y la clase ABC de
   cada artículo, NexoMRP propone stock de seguridad, punto de reorden y lote mínimo.
2. Cada fila muestra el valor actual, el sugerido y por qué. **Aceptar** lo guarda en los parámetros de
   planificación del artículo; **Descartar** lo quita.

**Anomalías**

Cada mañana NexoMRP revisa los consumos semanales fuera de lo habitual (últimas 4 semanas) y las entregas
de proveedores que tardaron más del doble de lo pactado; cada hallazgo nuevo llega como alerta. **Revisar
ahora** lo hace en el momento y **Marcar revisada** lo saca de la lista.
