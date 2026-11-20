# Cambios del 04/11/2026: consola de plataforma, plan Gratis, IA y empresa de ejemplo

Respuesta a los 13 pedidos después de la verificación del 03/11. Qué se encontró, qué se hizo y cómo se comprobó.

## 1. Restaurar «Configuración y personalización»

**La queja:** "no me cambió nada cuando quise restaurar".

Se reprodujo con la API y con la pantalla. Había tres defectos:

| Defecto | Por qué parecía que no pasaba nada | Corrección |
|---|---|---|
| La pantalla no volvía a leer el tema | La base sí cambiaba, pero los colores, el logo y el menú seguían iguales hasta recargar | `respaldos.ts` vuelve a cargar `TenantThemeService` al restaurar ese módulo |
| Una empresa que respaldó sin personalizar nada no tenía fila en `tenant_ui_config` | No había nada que devolver: lo personalizado después se quedaba | Las tablas de estado (`TablaRespaldo.estado`: parámetros, calendario, personalización) quedan iguales al respaldo también por módulos |
| Borrar un día del calendario y crearlo de nuevo daba 409 "depende de otros módulos" | El mismo valor único con otra llave primaria | `MotorRespaldo.quitarRecreados` quita el recreado antes de escribir; vale para cualquier tabla con restricción única |

Además: el resultado habla de módulos (no de `tenant_ui_config`), cada módulo dice qué guarda y el
aviso de plan ya no decía "Intermedio y Avanzado" cuando también lo trae Básico. La apariencia personal
(modo oscuro, voz) **no** se respalda: es de cada persona, y la pantalla lo dice.

Prueba: `RespaldoPostgresIntegrationTest.laConfiguracionVuelveAComoEstabaEnElRespaldo` (PostgreSQL) y
`respaldos.spec.ts`. Con la pantalla: `scripts/verificacion/consola_e2e.mjs` cambia a Morado, restaura y
comprueba que `--tenant-primary` vuelve sin recargar.

## 2. Plan Gratis y competencia

**La queja:** "el plan gratuito no tiene lo más mínimo para ser un MRP y ejecutar un plan maestro".
Era cierto: no tenía pedidos, ni plan maestro, ni MRP. Investigado el 04/11/2026:

| Competidor | Plan gratis | Lo que limita |
|---|---|---|
| [Katana](https://katanamrp.com/pricing/) | Todas las funciones | 30 SKU; usuarios sin límite |
| [Odoo](https://www.odoo.com/pricing) | Una app completa, para siempre | Una sola app; usuarios sin límite |
| [Zoho Inventory](https://www.zoho.com/inventory/pricing/) | Inventario con artículos compuestos | 50 pedidos, 1 usuario, 2 almacenes |
| [MRPeasy](https://www.mrpeasy.com/pricing/) | Sin plan gratis: 15 + 15 días de prueba | Desde USD 49 por usuario; MPS solo en Enterprise |

Conclusión: **lo gratis se limita por volumen, no quitando la planificación**. `V45` deja a Gratis con el
ciclo completo (catálogo, BOM, inventario, pedidos, plan maestro, ATP, MRP, alertas y respaldos manuales)
con **3 usuarios, 2 almacenes y 100 artículos**, sin tarjeta y **sin vencimiento**. Básico suma volumen,
proveedores y respaldos automáticos; Intermedio, reportes; Avanzado, lenguaje natural y voz.

El vencimiento de 14 días nunca se aplicaba (`SuscripcionInterceptor` dejaba pasar a Gratis), aunque la web
lo prometía. Ahora la vigencia queda vacía (`fecha_fin` admite NULL) y los textos dicen la verdad.

## 3. Pagos: qué es automático

- **Tarjeta:** ya era automática. Stripe confirma el cobro y el plan se activa al momento.
- **QR y transferencia:** el banco no avisa a NexoMRP; solo hay un número de comprobante. Por eso había que
  verificar. Ahora `Aprobar QR y transferencia automáticamente` (en **Ajustes**, encendido en producción por
  `V45`) activa el plan al momento y lo deja en **Pagos** como "Comprobante aprobado solo" para revisarlo
  después con el extracto. Si no aparece, se suspende la empresa desde su ficha. Apagado, funciona como antes.
- **No hay renovación automática:** Stripe se usa con cobros de una sola vez. Al vencer, la empresa renueva
  desde **Mi suscripción**. Cobrar solo cada mes necesita guardar la tarjeta en Stripe (Subscriptions): queda
  pendiente.

## 4. Consola del Super Admin

Detalle en [saas/consola-super-admin.md](saas/consola-super-admin.md). Nuevo: crear empresa con su Admin, editar
sus datos, crear y editar miembros, **Planes** (precios, límites, módulos, retirar), **Pagos** y **Ajustes** (cobros,
registro abierto, aviso para todos, soporte y estado de los servicios). Sigue sin ver los datos operativos de las
empresas: es un requisito.

Se revisó qué tienen las consolas SaaS: empresas, planes y funciones, pagos, métricas, cuentas de plataforma,
auditoría, ajustes, avisos y estado de servicios. No se agregó **entrar como una empresa** (impersonar): contradice
el requisito de que el Super Admin no vea los datos de las empresas.

## 5. Reportes en lenguaje natural

**La queja:** "como hablamos tiene que salir su reporte". El asistente por voz solo buscaba palabras clave. Ahora:

- `QbeTraductorIa` traduce la frase a una consulta (o a un indicador: valor del inventario, quiebres o resumen) y el
  asistente **responde con el reporte**: cuántos hay, cuánto suman, con qué criterios y su tabla, y lo abre en Consultas.
- La instrucción lleva cómo interpretar frases habladas y los **rangos de fecha ya calculados**: el modelo se
  equivocaba de semana. Sin modelo, el intérprete local entiende las frases más comunes.
- Consultas nuevas: productos pedidos (quién pidió qué), movimientos, proveedores y alertas de la corrida.
- `ORDENES_MRP` traía las órdenes de **todas** las corridas repetidas: ahora solo las de la vigente, con la misma regla que el
  Catálogo y el tablero, y con pruebas de varias corridas. Regla y consumidores en
  [reportes/reportes-avanzados-qbe-bi.md](reportes/reportes-avanzados-qbe-bi.md).
- Con un `429` del proveedor (límite por minuto) se espera lo que pide y se reintenta una vez.
- Formato de Bolivia en lo que se lee: `432.010,27` y `04/11/2026`.

Se probó con 35 frases habladas: `scripts/verificacion/frases_ia.py`. Lista y resultado en
[reportes/reportes-avanzados-qbe-bi.md](reportes/reportes-avanzados-qbe-bi.md).

## 6. Empresa de ejemplo con claves simples

Todas las cuentas de las 13 empresas de demostración entran con su correo y la clave **`12345678`**, a pedido del
equipo: son datos ficticios, sin nada real. **El Super Admin no**: su clave sigue en los secretos del despliegue, porque
administra la plataforma completa. Si tus compañeros necesitan entrar como Super Admin, créales una cuenta en
**Usuarios de plataforma**. Lista en [datos-de-demostracion.md](datos-de-demostracion.md).

`poblar-produccion.py` deja cada cuenta con su correo y la clave usando la consola (`unificar_cuentas`), y libera las
órdenes que ya debían empezar: ahora hay órdenes **Liberadas** además de planificadas, con **Liberar**, **Cancelar** y
**Reabrir** en el detalle de la corrida (`PATCH /api/mrp/ordenes/{id}/estado`, permiso `MRP_EJECUTAR`).

## 7. App móvil

Versión 1.2.0. Nuevo: **Preguntar** (lenguaje natural, plan Avanzado), **Liberar** una orden, y para el Super Admin
**Nueva empresa**, miembros de cada empresa, **Pagos** con la aprobación automática y **Planes**. Ver
[movil/hu54-app-movil-y-escaneo.md](movil/hu54-app-movil-y-escaneo.md).

## 8. Respuestas directas

- **¿Cómo accedo a las bitácoras?** Admin: **Administración › Bitácora**. Super Admin: **Plataforma › Bitácoras**, o la
  pestaña **Bitácora** de la ficha de una empresa. La de la plataforma se ve sin clave; las de las empresas y la caja negra
  piden `BITACORA_CLAVE`, que está en Secret Manager (`gcloud secrets versions access latest --secret=nexomrp-bitacora-clave`).
- **Para no perder el contexto:** [AGENTS.md](../../AGENTS.md) es corto y dice dónde está cada cosa; la historia de la
  unificación de ramas pasó a [../sprint-2/unificacion-ramas-historico.md](../sprint-2/unificacion-ramas-historico.md).
- **Para no fallar en los detalles:** skill `verificar-nexomrp` (`.claude/skills/`) y `scripts/verificacion/`, que
  repiten lo que antes se comprobaba a mano. `PermisosConEfectoTest` falla si un permiso no controla nada.

## 9. Lo que encontró la ruta de presentación

La [ruta](../entregables/ruta-sprint-2-y-especial.md) se escribió probándola: cada paso entró con su cuenta, y se miraron las
capturas. Salió esto, que ninguna prueba veía:

- **Excel y PDF**: fechas `2026-11-04T09:55:28Z`, cantidades `5.0000` y columnas `W45`. Ahora se leen como la pantalla
  (`TextoLegible.dato`). Un **PDF se abre y se lee**: `scripts/verificacion/exportes.py` revisa cada descarga por dentro.
- **Excel de Inventario proyectado desde el catálogo**: salía un archivo sin datos que decía "Reporte generado"; ese reporte se
  descarga por su propia ruta, y el catálogo ahora responde 400.
- **Alertas y excepciones del MRP** con fechas `2026-10-28`: corregidas al generarlas, y `V46` corrige las ya guardadas. La auditoría
  de pagos no se reescribe: sus motivos viejos se leen con el formato de hoy.
- **Pedido sin código**: `PED-2-1793790929464`. Ahora `PED-2026-0082`.
- **Planes**: "BASICO" sin tilde en la página pública y en la portada.
- **Menú**: "PLANIFICACIÓN DE REC" y "Empresas y suscripcio…" cortados. Ahora "Planificación MRP" y "Empresas".
- **Botón de ATP**: solo una lupa, y el manual decía "Consultar ATP". Ahora dice **Consultar**.
- **"43 quiebres críticos" junto a semanas "Estable"**: no se contradicen, porque el panel cuenta las órdenes planificadas y el
  reporte de faltantes no, pero no se entendía. Ahora lo dice.
- **Consulta QBE**: dos botones **Exportar CSV** repetían **Descargar › CSV**.
- **Palabras de programador**: "El backend normalizará…", "servidor backend", "por tenant", "Multitenant". El recorrido ahora las caza.
- **Manual**: las pestañas de la corrida se llamaban distinto en el manual (**Matriz MRP por Artículo**, **Mensajes de Excepción**).

La revisión del código sumó tres más: **una simulación pasaba por la corrida vigente** en reportes y asistente (ahora manda la última
oficial, `corridaVigente`); **se podía poner precio al último plan gratuito**, y el registro público dejaba de funcionar; y **un plan
retirado se podía contratar** llamando a la API. Lo gratis se decide por el precio en toda la web, no por el nombre.

La última batería de frases encontró que **"stock del almacén de terminados" a veces devolvía todo el stock** con un título que decía
lo contrario: el modelo dejaba el almacén solo en el título. La instrucción ahora exige que todo lo nombrado quede como filtro, y el
intérprete local reconoce el almacén por la palabra que lo distingue, aunque venga en plural.

El registro de filtros descartados mostró otra causa: **"nos queda pino" llegaba con el operador `CONTENIE`**, mal escrito por el modelo;
el filtro se tiraba en silencio y salía todo el stock con el título "Stock de pino". Ahora se aceptan esos errores de escritura, y **un
filtro que no se entiende invalida la traducción** y responde el intérprete local: nunca un reporte más amplio con un título que promete
otra cosa. También se suman el tipo de artículo a las existencias ("qué productos terminados tengo") y las semanas de "este mes".

También se comprobó que Ana (Planificador) **solo consulta** el plan maestro y Marco (Jefe de producción) lo edita: es una decisión
de permisos del Sprint 2 (`V16`), no un defecto, y la ruta reparte así los pasos.

## 10. Lo que encontró el despliegue

`674fea3` llegó a producción con `V45` y `V46` aplicadas. La ruta pasó 50 de 50 pasos y el
[recorrido](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41855458175) vio 25 cuentas y 364 vistas, con dos anotaciones.
La [carga de datos](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41854588036) dejó un aviso.

- **La descarga de 18 s era un reinicio del backend.** El Kárdex en PDF tardó 18,6 s en la web y 1,5 s en el backend. Parecía un
  caso aislado, pero los registros muestran `Memory limit of 512 MiB exceeded` a las 15:17:20 y un arranque nuevo a las 15:17:38.
  El backend vivía al 90-99 % de sus 512 MiB incluso en reposo, y ya había pasado cinco veces en dos días: esta vez con varias
  exportaciones seguidas, tres veces con muchas peticiones de parámetros de artículos y una sin peticiones justo antes. Ahora tiene
  1 GiB (`deploy-gcp.yml`). La revisión después de desplegar busca también `Memory limit`.
- **Órdenes Planificadas quedaba 13 px por fuera a 1280 px** desde que se agregó la columna **Acción**, y la etiqueta **Sem 45** se
  partía en dos líneas. Con menos relleno y la etiqueta sin salto, en local queda en 0 px, también con una letra monoespaciada como
  la de Linux, que es la del recorrido.
- **Etiquetas partidas en toda la web.** Ninguna prueba las veía: el recorrido las anota ahora como `etiqueta-partida`, y en local
  encontró 33 en diez pantallas: **Calendario**, las cabeceras de **Reportes** (Corrida, Año, MPS Total, Cumplimiento…), **Faltantes
  Críticos**, **Mensajes de Excepción**, **Bitácora**, **Pagos** y **Usuarios** ("Super Admin"). Ahora no se parten.
- **Calendario a 1280 px.** Un día mide 85 px: "No laborable" y "Descanso" se salían de su celda y se cortaban. Hasta 1536 px cada
  día muestra el punto de la leyenda, como en el celular, con su nombre al pasar el cursor; desde ahí, la etiqueta. El paginador
  ya no deja el `»` solo en otra línea.
- **Café de los Yungas: 3 salidas rechazadas por stock.** Su historia cambió (ahora tiene pedidos y plan maestro) y sus movimientos
  anteriores siguen en producción, así que esas salidas ya no caben. Son datos de ejemplo y el stock nunca queda negativo. La carga
  repetirá el aviso cada vez que corra.

Los cinco `503` de `/actuator/health` a las 15:07 son del propio despliegue: pregunta mientras el servicio termina de arrancar, y
después responde bien.

**Con esos arreglos en producción (`7a7ecaf`):** la ruta pasó 50 de 50 pasos y el
[recorrido](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41871147985) vio 25 cuentas y 364 vistas, sin anotaciones. El
backend no pasó de unos 560 MiB de su nuevo límite de 1 GiB ni se reinició.

**La app 1.2.1** corrige lo que solo se veía contra la nube: esperaba al servidor 20 s y este tarda hasta 23 s en despertar
([detalle](movil/hu54-app-movil-y-escaneo.md#versión-121-04112026)).

## Pendientes conocidos

- Renovación automática con tarjeta (Stripe Subscriptions).
- Idioma: unos 104 de 740 textos.
- Firefox, análisis de dependencias del backend y prueba de penetración.
- El correo de recuperación necesita SMTP (`SMTP_HOST`, `SMTP_USERNAME`, `SMTP_PASSWORD`); mientras tanto, enlaces.
- El valor del inventario no incluye mano de obra.
- Reportes › Kárdex, en pantalla y al descargar: **Ajuste de Inventario** no trae nada (se guarda como `AJUSTE_POSITIVO` o
  `AJUSTE_NEGATIVO`), **Transferencia entre Almacenes** tampoco (no existe ese tipo: un traspaso es una salida y una entrada), y
  **Fecha Hasta** deja fuera ese mismo día, porque compara la fecha como texto. Comprobado en local el 04/11.
- Reportes no tiene selector de almacén ni de artículo en Kárdex y MPS, aunque el catálogo de la API los ofrece y la descarga ya
  los respeta (ver `reportes/reportes-avanzados-qbe-bi.md`).
