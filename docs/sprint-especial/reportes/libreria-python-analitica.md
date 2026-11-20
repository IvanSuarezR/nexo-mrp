# Librería de Python para análisis de datos

Responde al punto 4 de los [requisitos de la docente](../requisitos-docente.txt): "librería de Python para análisis de
datos dinámicos". El código y el modo de uso están en [`scripts/analitica/`](../../../scripts/analitica/README.md); este
capítulo guarda las decisiones y cómo se comprobó.

## Decisiones

- **Se usa desde un cuaderno o un script, no desde la web.** El requisito pide una librería y no aclara dónde se usa.
  Falta confirmarlo con la docente. Para llevarla a la web haría falta un servicio aparte, porque Cloud Run solo corre el
  backend Java.
- **Trabaja sobre las exportaciones de reportes.** Traen datos que la consulta dinámica no tiene: costo y valor del
  artículo, unidades por pedido y el Kárdex. Así la librería ve los mismos datos que descarga una persona en la web.
- **Multi-tenant y permisos los pone el servidor.** La librería inicia sesión con correo y clave, y la empresa sale del
  token. No envía ningún identificador de empresa, así que no puede pedir datos de otra.
- **Las órdenes MRP vienen de `GET /api/mrp/corridas/{id}/ordenes`, no de una exportación.** Desde el PR #25 la consulta
  dinámica `ORDENES_MRP` cuenta solo la corrida vigente, pero no dice cuál es. Por eso este reporte también
  exige `MRP_CONSULTAR`.
- **La corrida por defecto es la vigente: la última oficial completada (Sprint 3, Sp3-29).** Una simulación solo cuenta si la
  empresa no tiene ninguna oficial, igual que en el servidor (`corridaVigente`). El código queda en `tabla.attrs['corrida']`.
  Para fijar otra, pasa `corrida_id` a `ordenes_mrp` o a `faltantes`.
- **La rotación usa el saldo al cierre de cada día.** La primera versión promediaba solo los saldos inicial y final, y
  daba cifras infladas: en la demostración, los artículos parten de cero y terminan con poco.

## Cómo se comprobó

El 04/11/2026, contra un backend local con PostgreSQL y `scripts/poblar-produccion.py`, con la cuenta de administración
de Muebles Chiquitanos. Los resultados de la librería se cruzaron con otros endpoints:

| Dato | Librería | API |
|---|---|---|
| Valor del inventario | 427 370,27 BOB | `/catalogo/analitica/pareto-abc`: 427 370,27 |
| Valor en la clase A | 345 738,25 BOB (80,9 %) | Lo mismo |
| Artículos activos | 82, con 1 sin costo | 82, con 1 sin costo |
| Pedidos | 76: 3 atrasados, 6 en riesgo, 22 a tiempo, 42 completados, 3 cancelados | `/catalogo/analitica/pedidos-servicio`: lo mismo |
| Movimientos del Kárdex | 1372 | `/catalogo/kardex-movimientos`: 1372 |
| Entradas y salidas del Kárdex | 106 509,9 y 81 852,85 | `/catalogo/analitica/kardex-flujo`: lo mismo |
| Faltantes | 43 artículos, 447,8975 unidades | `/faltantes-criticos`: lo mismo |
| Órdenes de la última corrida | 466 | Total de esa corrida: 466. `ORDENES_MRP`: 1398, de 3 corridas |

También se comprobó:

- **Aislamiento:** con la cuenta de otra empresa, Confecciones Andinas, salen sus 13 artículos, sin códigos en común con
  Muebles Chiquitanos.
- **Accesos:** el Super Admin, el comprador y el almacenero reciben 403, una empresa con el pago pendiente recibe 402 y
  una clave incorrecta, 401. Cada caso da un mensaje claro.

Las pruebas automáticas no usan la red, pero CI todavía no las ejecuta: se corren a mano, como indica el README. Se
probó con Python 3.14 y pandas 3.1.

## Límites conocidos

- La rotación se mide en unidades, por artículo. Los saldos se reconstruyen con el Kárdex, así que dependen de que esté
  completo. Las fechas del Kárdex están en UTC, y un movimiento de la noche puede contar en el día siguiente.
- Las unidades de `ordenes_por_semana` suman artículos distintos: sirven como volumen, no como cantidad física.
- `reportes.kardex` solo filtra por fechas. Para filtrar por almacén o artículo, usa el DataFrame: la exportación del
  servidor ignoraba esos filtros hasta el [PR #24](https://github.com/IvanSuarezR/nexo-mrp/pull/24), sin integrar aún
  al 04/11/2026.
