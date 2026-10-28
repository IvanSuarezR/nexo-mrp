# HU-50 · Bitácora de auditoría (caja negra)

Registra de forma inmutable quién hizo qué, cuándo y desde dónde, y permite comprobar que nadie la
alteró. Responsable original: Jose Daniel Yavita Cardozo (no subió código); implementada en
`staging-main`.

## Qué se registra

Un filtro HTTP (`auditoria/AuditoriaFilter`) dentro de la cadena de Spring Security registra sin tocar
el código de los módulos:

| Se registra | Operación |
|---|---|
| Todo POST, PUT, PATCH y DELETE de `/api/**` | `CREAR`, `ACTUALIZAR`, `MODIFICAR`, `ELIMINAR` |
| Inicio de sesión correcto / fallido | `INICIO_SESION`, `INICIO_SESION_FALLIDO` |
| Cierre de sesión | `CIERRE_SESION` |
| Peticiones sin token válido (401) y sin permiso (403) | `NO_AUTENTICADO`, `ACCESO_DENEGADO` |
| Consultas y verificaciones de la propia bitácora | `CONSULTA_BITACORA`, `VERIFICACION_BITACORA` |

Las lecturas comunes (GET) no se registran. Cada registro guarda: usuario, empresa, fecha y hora (UTC,
milisegundos), IP (primera de `X-Forwarded-For` en Cloud Run), navegador (`User-Agent`), método, ruta,
operación, controlador y método que la atendió, entidad e id afectados, código HTTP de resultado y el
cuerpo enviado **con contraseñas, tokens y claves reemplazados por `***`**.

Si registrar falla, la operación del usuario no se interrumpe y el error queda en el log del servidor.

## Inmutabilidad y verificación

- **Cadena SHA-256:** cada registro guarda el hash del anterior de su cadena (una por empresa y otra
  para la plataforma). La cabeza de cada cadena (`bitacora_cadena`) se bloquea con `SELECT … FOR
  UPDATE`, así dos instancias no enlazan dos registros al mismo anterior.
- **Base de datos:** `V37__bitacora_auditoria.sql` crea disparadores que rechazan `UPDATE`, `DELETE` y
  `TRUNCATE` sobre `bitacora_auditoria` (probado en PostgreSQL con `AuditoriaPostgresIntegrationTest`).
- **Verificación:** `GET /api/auditoria/verificar` recalcula la cadena e indica el primer registro
  alterado, el que quedó huérfano por un borrado, o si faltan registros al final.

## Copia cifrada en archivos (bucket)

Además de la base de datos, cada 30 s (`BITACORA_INTERVALO_VOLCADO`) los registros nuevos de cada cadena
se cifran con **AES-256-GCM** y se escriben en un archivo nuevo:

```text
gs://grupo8-mrp-bitacora/<prefijo>empresa-<id>/<aaaa>/<mm>/<dd>/<instante>-<uuid>.log
gs://grupo8-mrp-bitacora/<prefijo>plataforma/...
```

La copia se arma **desde la base de datos**: la tabla `bitacora_volcado` (`V40`) guarda el último
registro copiado de cada cadena, y solo avanza después de escribir el archivo. Si el almacenamiento
falla o el backend se reinicia, la siguiente pasada retoma desde ahí y no se pierde ningún registro.
Con varias instancias, la fila de cada cadena se bloquea al copiar para que no escriban el mismo tramo.
Si el backend se cae justo después de escribir un archivo, ese tramo puede copiarse dos veces; el lector
descarta las copias idénticas.

Cada línea es `v1:` + Base64(nonce de 12 bytes | texto cifrado | etiqueta). El bucket tiene una
**política de retención de 30 días**: nadie, ni el propietario del proyecto, puede borrar ni sobrescribir
un archivo antes de ese plazo. La cuenta de servicio de Cloud Run solo tiene `storage.objectCreator`
sobre ese bucket.

## Leer la bitácora con Python

```bash
pip install -r scripts/requirements-bitacora.txt
# La clave está en Secret Manager (nexomrp-bitacora-clave); se lee con tu sesión de gcloud.
export BITACORA_CLAVE="$(gcloud secrets versions access latest --secret=nexomrp-bitacora-clave)"
python scripts/leer-bitacora.py --bucket grupo8-mrp-bitacora --cadena empresa-1
python scripts/leer-bitacora.py --bucket grupo8-mrp-bitacora --cadena empresa-1 --operacion ACCESO_DENEGADO --csv denegados.csv
```

El script descarga los archivos con `gcloud`, descifra cada línea, verifica la cadena de hashes (código
de salida 2 si hay problemas) y permite filtrar por usuario, operación, IP y fechas, o exportar a CSV
o JSON.

## API y pantalla

| Endpoint | Quién | Qué |
|---|---|---|
| `GET /api/auditoria` | Admin (su empresa) · Super Admin (plataforma) | Filtros `usuario`, `operacion`, `ip`, `resultado` (`EXITO`/`ERROR`), `desde`, `hasta`; paginado (`pagina`, `tamano`) |
| `GET /api/auditoria/verificar` | Ídem | Verificación de integridad |

Pantalla **Administración › Bitácora** (`/bitacora`): filtros, tabla paginada con detalle de cada
registro (navegador, operación del sistema, datos enviados, hash) y botón **Verificar integridad**.

## Configuración

| Variable | Uso |
|---|---|
| `ALMACENAMIENTO_PROVEEDOR` | `local` (disco, por defecto) o `gcs` |
| `BITACORA_CLAVE` | Clave AES-256 en Base64. Sin ella no se escriben archivos (la tabla sigue funcionando) |
| `BITACORA_BUCKET` | `grupo8-mrp-bitacora` en producción |
| `BITACORA_PREFIJO` | Carpeta inicial opcional (p. ej. `pruebas-locales/`) |
| `GCS_TOKEN_ACCESO` | Solo desarrollo: `gcloud auth print-access-token`. En Cloud Run se usa la cuenta de servicio |

El workflow `deploy-gcp.yml` crea el secreto `nexomrp-bitacora-clave` si no existe y lo inyecta como
`BITACORA_CLAVE`.

## Pruebas

- `AuditoriaIntegrationTest`: captura y contenido, sesiones y accesos rechazados, consulta con filtros
  solo para el Admin, detección de alteraciones y borrados, archivos cifrados que se descifran y copia
  que se retoma sin perder registros cuando el almacenamiento falla.
- `AuditoriaPostgresIntegrationTest` (con `NEXOMRP_TEST_POSTGRES_URL`): los disparadores rechazan
  UPDATE, DELETE y TRUNCATE.
- `bitacora.spec.ts`: pantalla, filtros y resultado de la verificación.
