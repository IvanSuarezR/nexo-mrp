# HU-53 · Respaldo y restauración de datos

Cada empresa respalda sus datos (todo o por módulo), los descarga y los restaura; según su plan, también
de forma automática. Responsable original: Carlos Pizarro Limpias (no subió código); implementada en
`staging-main`.

## Qué se respalda

Respaldo **lógico por empresa**: las filas de cada tabla del módulo filtradas por `id_empresa` (o por su
padre, en las tablas hijas), en un JSON comprimido con gzip.

| Módulo | Tablas |
|---|---|
| CATALOGO | articulo, parametro_planificacion |
| BOM | bom, bom_detalle |
| INVENTARIO | almacen, ubicacion, stock, movimiento_inventario |
| DEMANDA | pedido_cliente, pedido_cliente_detalle |
| PRODUCCION | plan_maestro_produccion |
| COMPRAS | proveedor, articulo_proveedor |
| CONFIGURACION | parametro_sistema, calendario_fabrica, tenant_ui_config, qbe_consulta_guardada |
| MRP | mrp_corrida, mrp_matriz_periodo, orden_planificada_mrp, mensaje_excepcion_mrp, mrp_pegging |

No se respaldan usuarios ni roles (restaurar no debe dejar a nadie sin acceso), la bitácora (es
inmutable), suscripciones ni pagos (los administra la plataforma) ni las unidades de medida (son
globales).

## Dónde se guardan

`gs://grupo8-mrp-respaldos/empresa-<id>/<aaaa>/<mm>/<dd>/<instante>-<manual|automatico>-<uuid>.json.gz`,
con versionado activado. El registro (`backup_empresa_registro`) guarda módulos, registros, tamaño,
autor y la suma **SHA-256**; al restaurar, si el archivo no coincide con su suma, no se toca la base.

## Restauración

Todo ocurre en **una sola transacción**: si algo falla, los datos quedan como estaban.

| Modo | Qué hace |
|---|---|
| `MODULOS` | Cada registro del respaldo vuelve a su estado guardado (recrea los borrados, revierte cambios); lo creado después se conserva, salvo en las tablas de estado |
| `COMPLETA` | Reemplaza todos los datos de la empresa por los del respaldo (requiere un respaldo de todos los módulos) |

**Tablas de estado** (`TablaRespaldo.estado`: `parametro_sistema`, `calendario_fabrica`, `tenant_ui_config`): guardan
cómo está configurada la empresa, no registros que se acumulan, así que por módulos también quedan iguales al respaldo.
Sin esto, una empresa que respaldó sin haber personalizado nada (sin fila) no podía volver a la apariencia por defecto.
Al restaurar, la pantalla vuelve a cargar el tema: antes la base cambiaba y los colores seguían iguales hasta recargar
(04/11/2026).

**Registros recreados** (`MotorRespaldo.quitarRecreados`): un registro borrado y creado de nuevo tiene otra llave primaria y
el mismo valor único (el mismo día del calendario, el mismo código). Se quita para que vuelva el del respaldo; si otros datos
dependen de él, la base lo impide y la restauración se cancela entera, con un mensaje que lo explica.

La **apariencia personal** (`usuario.tema_preferido`, la voz del navegador) no se respalda: es de cada persona.

Detalles: conserva los identificadores originales (`OVERRIDING SYSTEM VALUE`) para que las llaves
foráneas sigan cuadrando; desactiva dentro de la transacción el disparador de saldos
(`trg_movimiento_stock`) para no aplicar dos veces los movimientos; valida que cada fila pertenezca a la
empresa antes de escribir.

## Según el plan

| Plan | Manual (total o por módulo) | Automático |
|---|---|---|
| Gratis | Sí | — |
| Básico, Intermedio y Avanzado | Sí | Sí (`plan_suscripcion.backups_automaticos`) |

`V41` da el módulo `RESPALDOS` a todos los planes. El menú, la ruta y la API lo exigen. El Super Admin puede cambiarlo en **Planes**.

## Respaldos automáticos

El Admin elige frecuencia (diaria o cada lunes), hora (zona `America/La_Paz`) y cuántos conservar; los
más antiguos se eliminan solos. Un reloj interno revisa cada 15 minutos, pero en Cloud Run sin
instancias activas no corre. Por eso en producción lo dispara cada hora **Cloud Scheduler**, con el job
`nexomrp-respaldos` (activo desde el 03/11/2026). Para crearlo en otro proyecto:

```bash
TOKEN="$(gcloud secrets versions access latest --secret=nexomrp-respaldos-token)"
gcloud scheduler jobs create http nexomrp-respaldos \
  --location=us-central1 --schedule="0 * * * *" --time-zone="America/La_Paz" \
  --uri="https://nexomrp-backend-fetez4wexa-uc.a.run.app/api/plataforma/respaldos/programados" \
  --http-method=POST --headers="X-Programador-Token=${TOKEN}"
```

Cada respaldo automático queda en la bitácora como `RESPALDO_AUTOMATICO`; los manuales y las
restauraciones, como cualquier operación (HU-50).

## API y pantalla

| Endpoint | Uso |
|---|---|
| `GET /api/respaldos/modulos` | Módulos que se pueden respaldar |
| `GET /api/respaldos` · `POST /api/respaldos` | Listar · generar (`{"modulos": [...]}`, vacío = todo) |
| `GET /api/respaldos/{id}/descargar` | Archivo `.json.gz` |
| `POST /api/respaldos/{id}/restaurar` | `{"modo": "MODULOS" \| "COMPLETA", "modulos": [...]}` |
| `DELETE /api/respaldos/{id}` | Eliminar |
| `GET/PUT /api/respaldos/programacion` | Respaldos automáticos |
| `POST /api/plataforma/respaldos/programados` | Cloud Scheduler (cabecera `X-Programador-Token`) |

Solo el Admin de la empresa. Pantalla **Administración › Respaldos**.

## Pruebas

- `RespaldoIntegrationTest`: generación y descarga sin datos de otras empresas, aislamiento y
  permisos, programación con retención y disparo externo con token.
- `RespaldoPostgresIntegrationTest` (con `NEXOMRP_TEST_POSTGRES_URL`): restauración por módulos y completa
  en PostgreSQL, sin duplicar saldos, y rechazo de un archivo alterado.
- Probado además contra el bucket real con el backend local (716 registros, restauración por módulos y
  completa, la aplicación sigue operando).
