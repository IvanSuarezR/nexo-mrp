# HU-24 y HU-34 a HU-36 — Simulación comparada, pronóstico, parámetros sugeridos y anomalías

Rama `feature/sp3-hu24-34-36-ia`. Migraciones `V61__sugerencias_de_parametros.sql` y `V63__anomalias_ia.sql`. Pantalla
**Reportes › Inteligencia artificial** (`/ia`) y el diálogo **Comparar con la oficial** de **Motor MRP › Ejecución MRP**.

## Cómo está armado

```text
Web (/ia) ──> Backend /api/ia ──> servicio de IA en Python (FastAPI, Cloud Run "nexomrp-ia")
                             └──> si no hay URL o falla: el mismo cálculo en Java (AlgoritmosLocales)
```

- `servicio-ia/` es un servicio FastAPI sin estado: recibe series de números ya agregadas (semanas y cantidades), nunca nombres
  de personas ni acceso a la base. Rutas `GET /salud`, `POST /pronostico`, `POST /parametros`, `POST /anomalias`.
- El backend llama al servicio si `ANALITICA_URL` tiene valor (el despliegue la toma de Cloud Run); si no responde en unos
  segundos, calcula lo mismo en Java. La pantalla dice qué motor respondió: *Servicio de IA (Python)* o *Cálculo local del servidor*.
  `test_algoritmos.py` y `AlgoritmosLocalesTest` usan las mismas cifras, así los dos dan lo mismo.
- El despliegue (`deploy-gcp.yml`) publica el servicio antes que el backend (`--min 0 --max 1`, 512 MiB); si ese paso falla, el
  backend sale igual y usa el cálculo local. El CI corre `python3 -m unittest` del servicio.

## HU-34 Pronóstico de demanda

Pestaña **Pronóstico de demanda**: por producto terminado, la demanda semanal de los pedidos de las últimas 26 semanas y el
pronóstico de las próximas 4, 8 o 12.

- **Método**: suavizado exponencial con tendencia (Holt), con alfa y beta elegidos por el menor error en la historia. Con menos de
  6 semanas de pedidos usa el promedio; sin pedidos no pronostica. Nunca da negativos.
- **Banda**: mínimo y máximo donde cae 8 de cada 10 semanas (error de la historia, que se abre con el horizonte).
- **Llevar al plan maestro** (`MPS_EDITAR`) copia el pronóstico a la columna **Pronóstico** del MPS de esas semanas. Los pedidos
  firmes no se tocan; el **MPS final** se recalcula (el mayor entre pronóstico y pedidos firmes) solo si nadie lo había cambiado a
  mano. Se revisa en **Demanda y MPS**.

## HU-35 Parámetros sugeridos

Pestaña **Parámetros sugeridos**: **Calcular sugerencias** revisa los artículos con consumo en las últimas 26 semanas.

| Parámetro | Fórmula |
|---|---|
| Stock de seguridad | z × desviación semanal × √(plazo en semanas); z por clase ABC: A 2,05 (98 %), B 1,65 (95 %), C 1,28 (90 %) |
| Punto de reorden | consumo medio semanal × plazo en semanas + stock de seguridad |
| Lote mínimo | dos semanas de consumo medio |

Cada sugerencia muestra el valor actual, el sugerido y el porqué ("consumo de 10,0 por semana, plazo 14 días, clase A").
**Aceptar** (`ARTICULOS_EDITAR`) lo escribe en los parámetros de planificación del artículo; **Descartar** la quita. Hay una sola
sugerencia pendiente por artículo (tabla `sugerencia_parametro`).

## HU-36 Anomalías

Pestaña **Anomalías**, revisada cada mañana a las 06:30 (hora de Bolivia, `IA_CRON`) y a pedido con **Revisar ahora**:

- **Consumo fuera de lo normal**: una semana de las últimas 4 cuyo consumo se aleja de lo habitual (puntaje robusto con mediana y
  desviación absoluta mediana, mayor que 3,5; no cuenta las semanas en cero antes de que el artículo empezara a usarse).
- **Plazo de proveedor fuera de lo normal**: una recepción que tardó más del doble del plazo pactado.

Cada hallazgo nuevo genera un aviso *Anomalía* (lista de alertas y push) y queda hasta **Marcar revisada** (tabla
`anomalia_detectada`, sin repetir el mismo hallazgo).

## HU-24 Simulación comparada con la corrida oficial

En la consola de una corrida de tipo **Simulación**, **Comparar con la oficial** abre un cuadro con la simulación frente a la
corrida oficial vigente: órdenes planificadas (de compra y de producción), cantidad total, alertas del MRP, liberaciones vencidas,
costo de las compras y costo total, con la diferencia resaltada. Debajo, los artículos que cambian (hasta 50), ordenados por la
diferencia de costo. El costo usa el precio del proveedor predeterminado o el costo de la BOM.
API `GET /api/mrp/corridas/{id}/comparar` (`MRP_CONSULTAR`); comparar la oficial consigo misma responde 400.

## API (`/api/ia`)

| Ruta | Permiso |
|---|---|
| `GET /pronostico`, `POST /pronostico/aplicar` | `MPS_CONSULTAR`, `MPS_EDITAR` |
| `GET /parametros`, `POST /parametros/calcular`, `POST /parametros/{id}/aceptar`, `POST /parametros/{id}/descartar` | `ARTICULOS_CONSULTAR`, `ARTICULOS_EDITAR` |
| `GET /anomalias`, `POST /anomalias/detectar`, `POST /anomalias/{id}/revisada` | `REPORTES_CONSULTAR` |

El plan exige el módulo `REPORTES_IA` (`/api/ia/**`). En el menú, **Inteligencia artificial** aparece con `MPS_CONSULTAR`.

## Pruebas y verificación

- `AlgoritmosLocalesTest`, `servicio-ia/test_algoritmos.py` (8 pruebas), `IaIntegrationTest` (pronóstico, aplicar al MPS,
  sugerencias aceptadas y descartadas, anomalías sin repetir) y `ComparacionCorridasIntegrationTest`.
- En pantalla: pronóstico de *Biblioteca de cinco repisas* con su banda y el motor local, en español y en inglés.
