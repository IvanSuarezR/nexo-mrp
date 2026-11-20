# Librería de análisis de NexoMRP

Convierte los reportes de NexoMRP en DataFrames de pandas para analizarlos desde un cuaderno o un script. Inicia sesión
con una cuenta de empresa y solo ve los datos de esa empresa: el servidor la toma del token de la sesión.

## Instalación y credenciales

```bash
pip install -r scripts/analitica/requirements.txt
```

Las credenciales salen del entorno y la librería nunca las imprime: `NEXOMRP_URL`, `NEXOMRP_EMAIL` y `NEXOMRP_PASSWORD`.
La cuenta necesita los permisos `REPORTES_CONSULTAR` y `REPORTES_EXPORTAR`, y `MRP_CONSULTAR` para las órdenes. La del
Super Admin no sirve porque no pertenece a ninguna empresa.

## Ejemplo

Desde `scripts/`:

```bash
python -m analitica.ejemplo --excel analisis.xlsx
```

En un cuaderno, agrega `scripts/` a `sys.path` y:

```python
from analitica import ClienteNexo, analisis, reportes

nexo = ClienteNexo.desde_entorno()
catalogo = reportes.catalogo_abc(nexo)
kardex = reportes.kardex(nexo, '2026-05-01', '2026-10-31')

analisis.resumen_abc(catalogo)
analisis.rotacion(kardex, catalogo, '2026-05-01', '2026-10-31').head(10)
analisis.ordenes_por_semana(reportes.ordenes_mrp(nexo))

# Consulta dinámica sobre cualquier entidad: los campos salen de reportes.metadatos(nexo)
reportes.consulta(nexo, 'ARTICULOS', [{'campo': 'clasificacionAbc', 'operador': 'IGUAL', 'valor': 'A'}])
```

## Qué trae

| Reporte (`reportes`) | Origen en la API | Análisis (`analisis`) |
|---|---|---|
| `catalogo_abc` | `GET /api/reportes/catalogo/exportar` | `resumen_abc`, `pareto_inventario` |
| `kardex` + `catalogo_abc` | `GET /api/reportes/catalogo/exportar` | `rotacion` |
| `faltantes` | `GET /api/reportes/faltantes-criticos/export` | `resumen_faltantes` |
| `pedidos` | `GET /api/reportes/catalogo/exportar` | `situacion_pedidos`, `cartera_pedidos`, `cartera_por_cliente` |
| `ordenes_mrp` | `GET /api/mrp/corridas/{id}/ordenes` | `ordenes_por_semana` |
| `consulta`, `metadatos` | `POST /api/reportes/qbe/exportar`, `GET /api/reportes/qbe/metadatos` | Los que armes con pandas |

## Lo que conviene saber

- **Rotación:** salidas / inventario promedio, en unidades. El promedio usa el saldo al cierre de cada día, reconstruido
  desde la existencia actual con el Kárdex. Queda vacía si algún saldo da negativo (historia incompleta), y
  `rotacion_anual` también si el período tiene menos de 30 días.
- **Fechas:** las del Kárdex están en UTC.
- **Clase ABC:** es la que asignó el sistema por consumo anual. `resumen_abc` muestra cuánto valor del inventario actual
  hay en cada clase, y `sin_costo` cuenta los artículos sin costo, que no suman valor.
- **Órdenes MRP:** son de una sola corrida, por defecto la **vigente**: la última corrida oficial completada (una
  simulación solo cuenta si no hay ninguna oficial), la misma regla del servidor. La consulta dinámica `ORDENES_MRP`
  usa esa misma corrida, pero no dice cuál es: `ordenes_mrp` la deja en `tabla.attrs['corrida']`.
- **Topes del servidor:** 20 000 filas en los reportes y 5 000 en la consulta dinámica. Al llegar al tope se emite un
  `warning`, porque puede haber más datos: filtra por fechas o por criterios.

## Pruebas

No usan la red. Desde `scripts/`:

```bash
python -m unittest discover -s analitica/tests -t .
```
