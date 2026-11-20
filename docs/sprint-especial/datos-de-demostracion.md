# Datos de demostración y recorrido desde afuera

Cómo se llena producción con datos creíbles y cómo se comprueba, con un navegador real y cada rol, que la web
funciona. Todo es ficticio: nombres de personas, empresas y clientes; los correos usan el dominio reservado `.test`.

**Todas las cuentas de las empresas de ejemplo entran con la clave `12345678`**, a pedido del equipo, para presentar y
probar (`CLAVE_EJEMPLO` en `scripts/demo/modelo.py`). **La del Super Admin no**: sigue en los secretos del despliegue.

## Qué se carga

Trece empresas, una por cada combinación de plan y estado que la consola del Super Admin tiene que saber mostrar:

| Empresa | Ciudad | Plan | Estado | Para qué sirve |
|---|---|---|---|---|
| **Muebles Chiquitanos S.R.L.** | Santa Cruz | Avanzado anual | Activa | La fábrica principal: todo lo que se presenta |
| Confecciones Andinas S.R.L. | La Paz | Intermedio anual | Activa | Plan con MRP, sin reportes por voz |
| Lácteos del Valle S.A. | Cochabamba | Básico | Activa, **mejora por verificar** | Aprobar o rechazar un cambio de plan |
| Metalúrgica Cruceña S.R.L. | Warnes | Avanzado anual | Activa | Otra empresa grande, para ver el aislamiento |
| Imprenta Gráfica Sucre S.R.L. | Sucre | Básico | **Suspendida** | Qué ve una empresa bloqueada |
| Plásticos del Sur S.R.L. | Tarija | Intermedio | **Vencida** | Vigencia terminada |
| Cerámica Roja Beni S.R.L. | Trinidad | Básico | Activa, vence el 23/11 | Indicador "vencen en 30 días" |
| Café de los Yungas S.R.L. | Coroico | Gratis | Activa, no vence | El ciclo MRP completo en el plan gratuito |
| Chocolates Amazonía S.R.L. | Riberalta | Intermedio anual | Activa, **mejora rechazada** | Historial de la suscripción |
| Bebidas del Chaco S.A. | Yacuiba | Avanzado | Activa | Reportes por voz en otro rubro |
| Panificadora La Espiga S.R.L. | Cochabamba | Intermedio | **Pago por verificar** | Aprobar un alta |
| Envases Potosí S.R.L. | Potosí | Intermedio | **Pago por verificar** (transferencia) | Aprobar un alta |
| Calzados Illimani S.R.L. | El Alto | Básico | **Pago rechazado** | Alta rechazada con motivo |

**Muebles Chiquitanos** tiene seis meses de historia (mayo a noviembre de 2026): 85 artículos de todos los tipos y
orígenes, 41 BOM (activas, un borrador, una inactiva y juegos fantasma), 7 almacenes con ubicaciones (uno cerrado),
17 proveedores con precios en bolivianos y alternativos (uno dado de baja), 81 pedidos en todos los estados (hay dos
atrasados), unos 1370 movimientos de Kardex, 25 semanas de plan maestro que cruzan el fin de año, una simulación y
una corrida oficial del MRP, 6 consultas QBE guardadas, respaldos, colores y logo propios, feriados de Bolivia en el
calendario, alertas leídas y sin leer, y un equipo de 15 personas con correo y teléfono. Del Sprint 3
(`Carga.cargar_sprint3`): cuatro órdenes de compra generadas del MRP (una recibida en parte, una aprobada, una por aprobar y
una en borrador), cuatro órdenes de producción (una liberada), el barniz con lote y un lote que vence en 25 días, una toma de
inventario físico abierta con una diferencia para aprobar, la versión 2 de una BOM en borrador y las sugerencias y
anomalías de la IA:

| Persona | Rol | Correo (clave `12345678`) |
|---|---|---|
| Rosa Justiniano | Administrador | `rosa.justiniano@muebleschiquitanos.test` |
| Luis Vaca | Almacenero | `luis.vaca@muebleschiquitanos.test` |
| Jhonny Mamani | Almacenero | `jhonny.mamani@muebleschiquitanos.test` |
| Silvia Añez | Almacenero | `silvia.anez@muebleschiquitanos.test` |
| Ana Suárez (usa modo oscuro) | Planificador | `ana.suarez@muebleschiquitanos.test` |
| Roberto Céspedes | Planificador | `roberto.cespedes@muebleschiquitanos.test` |
| Carla Rojas | Comprador | `carla.rojas@muebleschiquitanos.test` |
| Paola Menacho | Comprador | `paola.menacho@muebleschiquitanos.test` |
| Marco Gutiérrez | Jefe de producción | `marco.gutierrez@muebleschiquitanos.test` |
| Hugo Cuéllar | Jefe de producción | `hugo.cuellar@muebleschiquitanos.test` |
| Verónica Salvatierra | Asistente de ventas (rol propio) | `veronica.salvatierra@muebleschiquitanos.test` |
| Fernando Terrazas | Supervisor de calidad (rol propio) | `fernando.terrazas@muebleschiquitanos.test` |
| Gabriela Ribera | Auditor interno (rol propio, solo consulta) | `gabriela.ribera@muebleschiquitanos.test` |
| Mónica Flores | Imagen y marca (rol propio) | `monica.flores@muebleschiquitanos.test` |
| Daniel Chávez | Comprador, **cuenta desactivada** | `daniel.chavez@muebleschiquitanos.test` (no entra, a propósito) |

Admin de las demás empresas (clave `12345678`):

| Empresa | Correo |
|---|---|
| Confecciones Andinas (Intermedio) | `elena.quispe@confeccionesandinas.test` |
| Lácteos del Valle (Básico, mejora por verificar) | `ruben.rocha@lacteosdelvalle.test` |
| Metalúrgica Cruceña (Avanzado) | `alvaro.pedraza@metalurgicacrucena.test` |
| Imprenta Gráfica Sucre (suspendida) | `teresa.calvo@graficasucre.test` |
| Plásticos del Sur (vencida) | `marcos.baldiviezo@plasticosdelsur.test` |
| Cerámica Roja Beni (Básico, por vencer) | `yolanda.noe@ceramicaroja.test` |
| Café de los Yungas (Gratis) | `delfin.mamani@cafeyungas.test` |
| Chocolates Amazonía (Intermedio, mejora rechazada) | `nadia.roca@chocolatesamazonia.test` |
| Bebidas del Chaco (Avanzado) | `gustavo.aramayo@bebidasdelchaco.test` |
| Panificadora La Espiga (pago por verificar) | `jorge.cespedes@laespiga.test` |
| Envases Potosí (pago por verificar) | `marcela.ayaviri@envasespotosi.test` |
| Calzados Illimani (pago rechazado) | `wilson.limachi@calzadosillimani.test` |

Las demás cuentas de cada empresa salen de `python -m demo.cuentas` (desde `scripts/`).

## Cómo se genera

- `scripts/demo/historial.py` **simula la fábrica día a día** con las reglas del negocio: cada pedido completado se
  despacha en su fecha, lo despachado se fabricó antes consumiendo su BOM y lo consumido se compró al proveedor
  predeterminado al llegar al punto de reorden. Así el Kardex, los pedidos y los reportes cuentan la misma historia y
  ningún saldo queda negativo (`verificar` lo comprueba antes de enviar nada).
- Consumo anual, stock de seguridad, punto de reorden y políticas de lote se **deducen** de lo vendido y del plazo.
- La semilla es fija y `Azar` usa solo `random()`: la misma empresa genera siempre lo mismo y se puede repetir la carga.
- `scripts/demo/cargador.py` manda cada dato por la API **con la cuenta de quien lo haría**: los movimientos con los
  almaceneros, los proveedores con la compradora, el plan maestro con el jefe de producción, el MRP con la planificadora.
  Cada dato pasa las validaciones reales. Antes de crear algo pregunta si ya existe.
- `scripts/demo/sql.py` hace lo único que la API no permite, a propósito: **fechas pasadas y estados de pedidos**. Cada
  transacción se limita al NIT de una empresa de demostración y solo cambia fechas y estados; no toca saldos (el
  disparador de stock actúa al insertar) ni la bitácora, que es inmutable.

El orden importa y lo lleva `scripts/poblar-produccion.py`: registrar y aprobar, cargar por la API, ajustar fechas,
planificar con las fechas reales (el MRP y la consolidación usan los pedidos ya con su estado), dejar cada empresa en su
estado final y ajustar las fechas de las cuentas.

## Cómo se corre

En GitHub: **Actions › Datos de demostración › Run workflow**, sobre `main`. Toma los secrets `SUPER_ADMIN_*` y entra a
la base por el Cloud SQL Auth Proxy solo para las fechas. Se puede repetir: no duplica nada, deja cada cuenta con su
correo y la clave de ejemplo (`unificar_cuentas`) y libera las órdenes que ya debían empezar. Apaga la aprobación
automática de comprobantes mientras carga (las empresas de ejemplo necesitan pagos por verificar) y la devuelve como
estaba. Las empresas que ya quedaron suspendidas o vencidas no se vuelven a cargar, porque no pueden operar.

Fuera de GitHub, sin variables `PG*`, se omite el SQL y todo queda con la fecha de la carga:

```bash
python scripts/poblar-produccion.py http://localhost:8080
```

## Recorrido desde afuera

**Actions › Recorrido de la web** (`scripts/e2e-web/recorrido.mjs`, con Playwright). Entra con 25 cuentas (Super Admin,
cada rol de Muebles Chiquitanos, otras empresas por plan y las bloqueadas), abre cada pantalla de su menú, cada pestaña,
cada reporte, el detalle de la corrida MRP, el pegging, el ATP, el Kardex, el asistente y las bitácoras con clave, y
anota lo que un usuario notaría: respuestas de error de la API, peticiones de más de 8 s, errores de consola, reportes
sin filas, desbordes a 375 px, tablas cortadas y botones partidos a 1280 px y textos que no deberían verse (`undefined`,
códigos internos). No crea ni cambia datos.
Deja `resumen.md`, `resumen.json` y las capturas en el artefacto `recorrido-web` (14 días). El campo `solo` del flujo
acepta una expresión regular para recorrer algunas cuentas.

Para revisar las capturas de un vistazo conviene armar hojas de contacto: con cientos de imágenes, una por una no rinde.

## Pruebas que modifican datos

`recorrido.mjs` mira las pantallas y pulsa las descargas. Para lo demás hay tres pruebas en `scripts/e2e-web/` que se
niegan a correr fuera de `localhost`, porque cambian datos:

- `barrido.mjs`: abre cada opción del menú con cada rol y pulsa todo lo que no guarda; anota errores de la API, de la
  consola y botones sin nombre. Personalización guarda sola, así que cambia la apariencia de la empresa.
- `flujos.mjs`: llena y envía cada **Nuevo…** y la edición de la primera fila.
- `flujos-guiados.mjs`: los formularios con detalle o varios pasos (rol, pedido, estructura, MPS, MRP, respaldo, QBE…).

```bash
cd scripts && python -m demo.cuentas > cuentas.json
E2E_WEB_URL=http://localhost:4200 E2E_CUENTAS=cuentas.json E2E_SALIDA=salida node e2e-web/barrido.mjs
```

Usan `SUPER_ADMIN_*` y las cuentas de ejemplo (`cuentas.json` queda fuera de git), y Playwright se instala aparte como en
el recorrido. La ruta de presentación tiene las suyas: `e2e-web/ruta.mjs` solo mira y corre también en producción, y
`verificacion/ruta_en_vivo.mjs` hace las acciones en vivo, solo en local. Otras pruebas en
[scripts/verificacion/](../../scripts/verificacion/README.md): requisitos por API, consola del Super Admin y frases de la IA.

## Estado en producción (03/11)

- **Carga:** corrió sobre producción en 13 minutos (4833 llamadas), sin avisos ni movimientos rechazados. La repetición
  agregó 0 movimientos. Saldos sin negativos en el ensayo sobre PostgreSQL con el estado de producción. La última
  repetición, para recalcular la clase ABC y las corridas con el costo real, también agregó 0 movimientos y dejó
  `MRP-2026-S45-B` con 474 órdenes (antes 495, porque los kits ya no generan orden) y 4 corridas. Imprenta y Plásticos no
  se recargan por estar suspendida y vencida, así que conservan su clase ABC anterior.
- **Carga del 04/11 ([run 41854588036](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41854588036), sobre `674fea3`):**
  aplica la clave de ejemplo y libera órdenes. Agregó 0 movimientos, salvo en Café de los Yungas: 20 nuevos y 3 salidas rechazadas
  por stock (`CY-BOL-002`, `CY-GRA-001`, `CY-MOL-001`), porque su historia cambió y sus movimientos anteriores siguen ahí. El
  aviso se repetirá en cada carga y no deja saldos negativos.
- **Recorrido final del 04/11 ([run 41871147985](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41871147985), sobre `7a7ecaf`):**
  25 cuentas y 364 vistas en 12 minutos, 50 de 50 pasos de la ruta y 0 anotaciones, ahora también sin etiquetas partidas. Sin
  reinicios del backend ni 429; los únicos 5xx son los `503` de salud del propio despliegue. Corrige las dos anotaciones del
  [recorrido anterior](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41855458175), sobre `674fea3`
  ([detalle](cambios-2026-11-04-plataforma.md#10-lo-que-encontró-el-despliegue)).
- **Recorrido del 03/11 ([run 41762368550](https://github.com/IvanSuarezR/nexo-mrp/actions/runs/41762368550), sobre `fdc7db6`):**
  25 cuentas y 339 vistas en 12 minutos, con 0 anotaciones y sin bloqueos de la CSP: sin errores de la API ni de consola, sin peticiones de más de
  8 s, sin códigos internos, sin tablas ni botones que no quepan a 1280 px y sin desbordes a 375 px. El Capital Total de
  Muebles Chiquitanos es BOB 427.370,27, igual al cálculo independiente sobre la misma carga. En el recorrido anterior
  (`787cec6`) Cloud Run relevó la instancia del frontend y no hubo ningún 429 ni 5xx.
- **Comprobado en la nube:** respaldos en el bucket (manual y automático), bitácora íntegra y caja negra con clave
  (300 registros comparados, 0 diferencias, 2 s), exportaciones a Excel y PDF, y empresas bloqueadas con su mensaje.
- **La consola muestra 14 empresas:** las trece de la tabla y Empresa Principal Demo, que ya existía.
- **Correos:** las cuentas que salen de los secrets conservan el correo de esos secrets (`@mueblesdelsur.test`); las
  demás usan `@muebleschiquitanos.test`.
- **Vencimientos fijos:** Lácteos y Bebidas vencen el 20/11, Cerámica el 23/11 y la prueba de Café el 11/11. Repetir la
  carga no los renueva; se renuevan desde la consola del Super Admin. Muebles Chiquitanos vence el 01/05/2027.
- **No se probó en esta ronda:** la app móvil en un teléfono. La app solo cambió el texto de su guía; el backend agregó un
  campo al pegging y el APK actualizado es el artefacto `nexomrp-movil-apk` de CI.

## Tablas a 1280 px

El recorrido anotaba `tabla-cortada` cuando una tabla se desplazaba por dentro a 1280 px: la página no desbordaba, pero
la columna de acciones quedaba fuera de vista. Con el menú lateral abierto quedan 956 px para la tabla (941 con la barra
de desplazamiento de Windows); en Bitácoras, con su lista de empresas al lado, 746 (731). Ahora todas caben y a 375 px
siguen desplazándose dentro de su tarjeta.

| Pantalla | Por fuera en producción | Qué cambió por debajo de 1536 px (`2xl`) |
|---|---:|---|
| `/articulos` | 117–150 px | Sin ID. El origen pasa debajo de la descripción (hasta dos líneas). El candado de la clase ABC queda solo con ícono |
| `/compras/proveedores` | 44–115 px | Sin ID. El correo se recorta; razón social y contacto llegan hasta dos líneas |
| `/produccion/pedidos-clientes` | 84 px | No oculta nada: bajó el ancho mínimo de 1040 a 860 px y el cliente llega hasta dos líneas |
| `/mrp/ejecucion` | 65 px | Sin ID en corridas ni en órdenes. Las observaciones se recortan sin estirar la columna. En las tablas de la consola el código ya no se parte |
| `/mrp/politicas-lote` | 194–220 px | Sin ID. El tipo pasa debajo del código. El botón de guardar queda solo con ícono: disco si hay cambios, visto si ya se guardó |
| `/inventario/saldos` (Kardex) | 65 px | El motivo se recorta sin estirar la columna |
| `/saas-admin/bitacoras` | 228–232 px | La IP pasa debajo del usuario. Usuario y petición se recortan; al desplegar un registro se ven completos |
| `/bitacora` | 20 px | Usa la misma tabla que `/saas-admin/bitacoras`; antes tenía una propia |
| `/reportes` | 45 px | Las pestañas bajan a su propia fila. La descripción del inventario proyectado se recorta sin estirar la columna |

Todo lo recortado lleva el texto completo en el título (`title`). Desde 1536 px vuelven las columnas ID, Origen, Tipo e
IP y la palabra del botón. Los códigos largos tienen tope (120 px; 260 desde 1536 px) para que no empujen la tabla.

A 375 px la consola MRP recortaba su cabecera y la pestaña **Mensajes de Excepción** quedaba fuera de alcance: ahora
envuelven. El ícono de guardar de Políticas de lote se veía como un cuadrito porque el `class` estaba repetido.

**Cómo se comprobó (03/11):** el mismo `recorrido.mjs` contra un backend local con esta misma carga. Antes de los cambios,
con 6 cuentas, reproduce los excesos de producción: 47 anotaciones `tabla-cortada`, todas en estas ocho pantallas. Después,
con 18 cuentas y 353 vistas, 0 anotaciones y ningún otro problema. Aparte se midió con la barra de desplazamiento visible
y con textos de la API muy alargados (códigos de 40 caracteres, correos y rutas largas, IPv6); a 1280 y 375 px en claro y
en oscuro, y a 1024, 1536 y 1920 px en claro.

**Lo que no cubre:**

- **Empresas bloqueadas:** en local no se recorrieron, porque el perfil `local` deja a todas en plan Avanzado y activas.

## Errores que encontró este trabajo

Cargar datos reales y entrar con cada rol sacó a la luz errores que las pruebas no veían:

| Error | Efecto | Corrección |
|---|---|---|
| La restricción de `saas_pago_auditoria` no admitía `AJUSTE_SUPER_ADMIN` | **"Ajustar suscripción" del Super Admin fallaba en PostgreSQL** con error 400. H2 no aplica la restricción | `V43` y `AjusteSuscripcionPostgresIntegrationTest` |
| Las tablas de Reportes usaban `pTemplate`, que no se renderiza en PrimeNG 22 | **Inventario proyectado y Faltantes críticos solo mostraban el paginador** | Plantillas con `#`, como en el resto de la app |
| El calendario guarda todos los días del año y la pantalla los trataba como excepciones | Cada día normal aparecía como "Laborable especial" y **registrar un día especial daba "ya existe"** | Solo es especial lo que se aparta de la semana normal; registrar actualiza la fila si ya está |
| Reportes pedía `/api/mrp/corridas`, que exigía el permiso del MRP | Un rol propio con reportes y sin MRP recibía 403 | También lo permite `REPORTES_CONSULTAR` (la lista y la matriz; no las órdenes ni ejecutar) |
| Una empresa bloqueada no podía leer sus colores (402) | Dos avisos rojos al entrar y colores por defecto | La lectura de la apariencia no pide suscripción activa |
| Códigos internos en pantalla | `JEFE_PRODUCCION`, `PENDIENTE_VERIFICACION`, `MATERIA_PRIMA`, `LEAD_TIME_VENCIDO`, `true` | Nombres legibles |
| El pegging decía "Pedido #64" (identificador de la base) | No se podía ubicar el pedido | Código y cliente (`pedidoOrigen`) |
| El gráfico del tablero tenía la línea azul fija y la leyenda con el color de la empresa | Leyenda y línea no coincidían; rejilla clara en modo oscuro | Tokens del tema |
| El Kardex se abría con el calendario del filtro desplegado | Tapaba la tabla | Sin foco automático al abrir |
| "Actividad reciente" del tablero tomaba las primeras filas del Kardex | Mostraba lo más antiguo (mayo) | Ordena por fecha, de lo último a lo primero |
| "Bajo punto de reorden" contaba inactivos y fantasmas, y sin permiso de inventario todos | Un rol sin inventario veía 85 artículos por reponer | Solo activos con stock propio; sin permiso muestra "Sin acceso al inventario" |
| "Capital Total" multiplicaba consumo anual por existencias, en "$", y el BI usaba un valor fijo por clase ABC en "USD" | Muebles Chiquitanos parecía tener casi $2.000 millones en inventario | Precio de proveedor y materiales de la BOM, en la moneda de la empresa: unos Bs 427 mil ([detalle](reportes/reportes-avanzados-qbe-bi.md#34-valor-del-inventario)) |

## Lecciones

1. **Una prueba con H2 no sabe nada de las restricciones de PostgreSQL.** Lo que escribe en tablas con `CHECK` necesita
   una prueba `*PostgresIntegrationTest`.
2. **Una pantalla con pocos datos esconde errores.** Con 9 artículos nadie notaba una tabla que no renderiza si el
   encabezado de arriba tenía números; un reporte sin filas tiene que ser una alarma del recorrido.
3. **Entrar con cada rol vale más que entrar con el Admin.** El 403 de Reportes y los roles sin nombre legible solo se
   ven con un rol propio.
4. **Generar la historia con reglas evita los saldos negativos y las incoherencias** que aparecen al inventar filas a
   mano; y deducir parámetros del consumo evita calibrarlos uno por uno.
5. **Sin ráfagas de inicios de sesión:** el límite es de 30 por minuto y cada rechazo queda en la bitácora como inicio
   fallido. La carga deja 2,3 segundos entre uno y otro.
6. **Espera a que termine lo que estás midiendo.** Una captura tomada mientras decía "Descifrando" parecía un cuelgue;
   medir el tiempo mostró que eran 2 segundos.
7. **Mide con la barra de desplazamiento visible.** Playwright la oculta y en Windows resta 15 px: una tabla que "cabe"
   en el recorrido puede no caber en el navegador de una persona (`ignoreDefaultArgs: ['--hide-scrollbars']`).
8. **Prueba con textos peores que los de la demo.** Alargar las respuestas de la API con `page.route` mostró que un código
   largo sin espacios todavía empujaba tablas que con los datos de la demo ya cabían.
