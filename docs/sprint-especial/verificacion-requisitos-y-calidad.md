# Verificación de requisitos y calidad (actualizada el 04/11/2026)

Cada punto de [requisitos-docente.txt](requisitos-docente.txt) y cada característica de calidad de la norma ISO/IEC 25010,
con lo que se probó de verdad y lo que falta. Las pruebas que escriben datos corrieron en local (PostgreSQL con Flyway y la
carga de demostración); en producción solo corre el recorrido, que no cambia nada. Sobre `7a7ecaf` en producción: `V46`
aplicada, backend con 1 GiB, 50 de 50 pasos de la ruta y [recorrido](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41871147985)
de 25 cuentas y 364 vistas, sin anotaciones
([detalle](cambios-2026-11-04-plataforma.md#10-lo-que-encontró-el-despliegue)).

## Requisitos del Sprint Especial

| # | Requisito | Estado | Cómo se comprobó |
|---|---|---|---|
| 1 | SaaS para muchas empresas | Cumple | Una empresa se registra sola y empieza vacía. Cada una ve solo sus datos: abrir un artículo ajeno da 404 y `X-Tenant-Id` no cambia de empresa |
| 2 | Tres niveles y privilegios | Cumple | Super Admin sin acceso a los datos de las empresas (403). Rol propio de solo lectura: lee, y crear, editar y eliminar dan 403; otro módulo, 403. Ver y editar: edita, no crea. En la web no ve los botones, y las rutas ajenas lo llevan al tablero |
| 3 | Bitácora y caja negra | Cumple | La base rechaza `UPDATE`, `DELETE` y `TRUNCATE`. La cadena de hashes sigue íntegra incluso tras restaurar. Las claves salen enmascaradas. Caja negra con clave en local y producción |
| 4 | Reportes en cuatro niveles | Parcial | Reportes con filtros, QBE (también en palabras), Tablero BI y agente por voz funcionan, y el plan sin voz da 403. **La librería de Python está hecha en la rama `claude/wonderful-liskov-32697f`, sin integrar** |
| 5 | Personalización | Parcial | Colores, logo, menú, modo oscuro y voz (voz y velocidad del asistente). **El idioma cubre solo** menú, barra superior, inicio de sesión y Personalización: unos 104 de 740 textos |
| 6 | Copias de seguridad | Cumple | Manual y por módulos; restaurar una empresa devuelve sus datos sin tocar a las demás. El automático lo dispara cada hora Cloud Scheduler (`nexomrp-respaldos`) y ya corre de verdad: el 04/11 a las 06:00 UTC, las 02:00 que programó la empresa, quedó su archivo en `gs://grupo8-mrp-respaldos` |
| 7 | Manual, agente y celular | Cumple | Manual por nivel y módulo; agente guía en web y celular. Lo propio del celular: escáner, vibración, formularios táctiles y guía sin conexión |

La app se probó en un TECNO KM4 real (Android 15) contra el backend local: inicio de sesión, Admin y Almacenero, cada módulo,
registrar una entrada (23 → 28), rechazo de una salida mayor al stock, crear un artículo, abrir un pedido nuevo, modo claro y
oscuro, guía, sin conexión y cámara. Con la versión 1.2.1 y contra producción: inicio de sesión y dos lecturas de una etiqueta de
`PT-SIL-002` con la cámara ([detalle](movil/hu54-app-movil-y-escaneo.md#prueba-contra-la-nube-04112026)).

## Calidad (ISO/IEC 25010)

| Característica | Evidencia | Falta |
|---|---|---|
| **Adecuación funcional** | 43 comprobaciones de los requisitos por API; recorrido de 25 cuentas; 50 pasos de la ruta de presentación con cada cuenta y su cadena en vivo; 35 frases habladas contra la IA | Lo de la tabla anterior |
| **Eficiencia de desempeño** | Pantallas en 2 a 3 s en producción, sin peticiones de más de 8 s con el backend despierto. Al despertar, la primera espera llega a 23 s. Rutas por demanda. Ahora con gzip (`main` de 343 a 75 kB en producción, inicial de 983 a 209 kB) y caché de un año en archivos con hash | El presupuesto de 500 kB del inicial sigue excedido sin comprimir |
| **Compatibilidad** | Chrome, WebKit y Android 15. La web, la app y la API conviven sobre la misma API | Firefox no se pudo abrir en esta máquina |
| **Usabilidad** | axe (WCAG 2.1 AA): 0 incumplimientos en 29 pantallas, en claro y oscuro, y también con el tema de color más oscuro. Letra mínima de 12 px, 44 px en táctil, 375 y 1280 px sin desbordes | Lector de pantalla real, sin probar |
| **Fiabilidad** | Reintento de consultas ante cortes de Cloud Run, módulo que no carga se recupera solo, logo que falla no tira el tema, respaldos y restauración. Backend con 1 GiB: con 512 MiB Cloud Run lo reiniciaba bajo carga; ahora el recorrido completo no pasa de unos 560 MiB y no hay reinicios | Sin prueba de carga con muchas personas a la vez |
| **Seguridad** | JWT con revocación, BCrypt, RBAC en el servidor, multi-tenant, bitácora inmutable, límite de intentos, `npm audit` sin vulnerabilidades. Ahora CSP, HSTS y demás cabeceras en la web | Análisis de dependencias del backend y prueba de penetración, sin hacer |
| **Mantenibilidad** | 312 pruebas de backend, 286 de frontend y 35 de la app. Dominios separados con reglas de fronteras. Lint sin errores | Archivos grandes: `SaasService` (1312), `catalogo-reportes.html` (1242), `bom` y `articulo-detalle-dialog` (unas 800). Quedan 82 avisos de lint, sobre todo `any` |
| **Portabilidad** | Docker, perfiles `local`, `test` y `postgres`, Cloud Run sin ataduras en el código salvo el almacenamiento, que también funciona con archivos locales; APK por arquitectura | |

## Defectos que encontró esta verificación

| Dónde | Defecto | Corrección |
|---|---|---|
| Roles | 23 de 59 privilegios no los exigía ningún endpoint: marcarlos no hacía nada | `V44` los retira y `PERMISOS_CATALOGO` ya no los siembra; quedan 36, todos con efecto |
| Web en producción | Sin compresión, sin caché en archivos con hash y sin cabeceras de seguridad | `nginx.conf`. La CSP obligó a apagar `inlineCritical`, porque su script en línea habría dejado la web sin estilos; se detectó antes de desplegar |
| Contraste | Texto de apoyo, verdes, ámbar y rojos bajo 4.5:1 | Tokens del tema; 0 incumplimientos en axe |
| Políticas de lote | 38 campos sin etiqueta para lectores de pantalla | `aria-label` por artículo |
| Web | Etiquetas de PrimeNG en inglés ("First Page") y números `1,505.00` | `primeng-es.ts` y `LOCALE_ID` `es-BO`: `1.505,00` |
| App | Las tarjetas de módulos se desbordaban 11 px con la descripción en dos líneas; solo se ve en un teléfono real | Altura medida y proporcional a la letra del teléfono |
| App | El aviso de permiso de cámara chocaba con el visor; `24667.05` | Sin visor si hay error; `24.667,05` |
| Reportes | Un solo componente de 4000 líneas con cuatro pantallas y código muerto; dictado duplicado; barras de los gráficos sin teclado | Página, cuatro pestañas (`components/`) y `QbeEstado`; `core/voz/dictado.ts`; barras con teclado |
| Archivos | Excel y PDF con fechas `2026-11-04T09:55Z` y cantidades `5.0000`; el catálogo descargaba un Excel sin datos | `TextoLegible`; `exportes.py` lee cada descarga por dentro |
| Asistente | "Stock de pino" mostraba todo el stock: el modelo escribía mal el operador y el filtro se tiraba en silencio | Un filtro que no se entiende invalida la traducción y responde el intérprete local |
| Reportes | Una simulación pasaba por la corrida vigente | `corridaVigente`: la última oficial |
| Planes | Se podía poner precio al último plan gratuito y el registro dejaba de funcionar; un plan retirado se podía contratar por API | Validaciones y lo gratis por el precio, no por el nombre |

Lo que salió de escribir y probar la ruta de presentación, en [cambios-2026-11-04-plataforma.md](cambios-2026-11-04-plataforma.md#9-lo-que-encontró-la-ruta-de-presentación).

## Cómo repetirlo

- Requisitos por API, accesibilidad, frases con la IA, descargas y ruta en vivo: [scripts/verificacion/](../../scripts/verificacion/README.md), contra PostgreSQL local.
- Recorrido y ruta de presentación: **Actions › Recorrido de la web** ([datos-de-demostracion.md](datos-de-demostracion.md)).
- Teléfono: `flutter build apk --debug` y `adb reverse tcp:8080 tcp:<puerto del backend>`; así no se escriben datos ni claves reales.
