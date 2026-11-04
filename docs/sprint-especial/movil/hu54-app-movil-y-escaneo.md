# HU-54 · App móvil y escaneo óptico

App Android en Flutter (`mobile/`) que usa la misma API que la web. Cada usuario ve solo lo que le
permiten sus roles y el plan de su empresa, y registra movimientos de inventario escaneando el código
de barras o QR del artículo con la cámara. Responsable original: Carlos Pizarro Limpias (no subió
código); implementada en `staging-main`.

## Qué ve cada usuario

Una opción aparece si el usuario tiene **todos** los permisos que exige la API para usarla y el plan
de su empresa incluye el módulo. El Admin de la empresa tiene todos los permisos de su plan (mismo
criterio que la web). El Super Admin solo ve la consola de empresas.

| Opción | Permisos (claim `permisos` del JWT) | Módulo del plan |
|---|---|---|
| Movimientos (con escáner) | `INVENTARIO_CREAR` y `ALMACENES_CONSULTAR` | `INVENTARIOS` |
| Existencias | `INVENTARIO_CONSULTAR` | `INVENTARIOS` |
| Artículos | `ARTICULOS_CONSULTAR` | `CATALOGO` |
| Pedidos | `PEDIDOS_CONSULTAR` | `DEMANDA_PEDIDOS` |
| Planificación MRP | `MRP_CONSULTAR` | `MOTOR_MRP` |
| Alertas | `NOTIFICACIONES_CONSULTAR` | `NOTIFICACIONES` |
| Empresas | Solo Super Admin | — |

Ejemplos: el `ALMACENERO` ve Movimientos, Existencias y Artículos; una empresa sin el plan Avanzado no ve
Preguntar aunque el rol tenga el permiso. El servidor vuelve a validar todo en cada petición: el
menú solo evita mostrar lo que igual sería rechazado.

Desde el 30/10/2026 la app tiene una barra inferior con **Inicio**, **Ayuda** y **Ajustes**
(`pantallas/inicio.dart`, `ayuda.dart`, `ajustes.dart`; las pestañas conservan su estado). El
**Inicio** muestra la cabecera de la empresa (logo, nombre, color del menú, saludo, nivel y roles, y la
campana de alertas), un **Resumen** con cifras según el rol (stock disponible, alertas sin leer,
pedidos activos, órdenes del último MRP; para el Super Admin: empresas, activas y pagos por verificar,
que son las que aparecen primero en **Empresas** y cuentan como "por atender"), el botón **Escanear y
registrar** en el color de la empresa y **Tus módulos**. Cada cifra se pide solo si el rol y el plan
la permiten.

## Versión 1.2.1 (04/11/2026)

La app esperaba al servidor 20 s y, si no llegaba la respuesta, decía "No hay conexión". En producción, despertar el backend
tomó hasta 23 s y una pregunta a la IA puede tardar otro tanto: con conexión buena, entrar podía fallar la primera vez.

- `ApiCliente` espera 45 s. Sin red la petición falla enseguida, así que nadie espera de más.
- Si pasa ese tiempo dice "El servidor no respondió a tiempo", sin culpar a la conexión.
- A los 4 s de pulsar **Iniciar sesión** avisa que el servidor está despertando.
- El teclado ya no puede enviar el inicio de sesión dos veces mientras espera.

## Versión 1.2.0 (04/11/2026)

- **Preguntar** (`pantallas/preguntar.dart`, plan Avanzado): reportes en lenguaje natural con el mismo asistente de la web;
  se dicta con el micrófono del teclado, sin pedir otro permiso.
- **Planificación MRP**: mantener pulsada una orden para liberarla, cancelarla o reabrirla (`MRP_EJECUTAR`).
- **Super Admin** (`empresa_detalle.dart`, `plataforma.dart`): **Nueva empresa**, miembros de cada empresa (crear, editar,
  activar y desactivar), **Pagos** con el interruptor de aprobación automática, y **Planes** para ver precios, límites y
  empresas. Editar planes, ajustar suscripciones y las bitácoras siguen en la web.
- Con el plan Gratis ya aparecen Pedidos y Planificación MRP: el menú sale de los módulos que da la API.

## Qué se puede registrar desde el teléfono

Cada acción aparece solo si el usuario tiene el permiso; el servidor lo vuelve a comprobar.

| Pantalla | Acción | Permiso | API |
|---|---|---|---|
| Movimientos | Entradas, salidas y ajustes escaneando el código | `INVENTARIO_CREAR` | `POST /api/movimientos` |
| Artículos | **Nuevo artículo** (código escrito o escaneado, tipo, origen, unidad y plazo). Si un código escaneado no existe, ofrece registrarlo | `ARTICULOS_CREAR` | `POST /api/articulos` |
| Pedidos | **Nuevo pedido**: cliente, fecha comprometida y productos terminados buscados o escaneados, con su cantidad | `PEDIDOS_CREAR` | `POST /api/pedidos-clientes` |
| Pedidos | **Cancelar** un pedido en borrador o confirmado | `PEDIDOS_CANCELAR` | `DELETE /api/pedidos-clientes/{id}` |
| Planificación MRP | **Ejecutar MRP** y ver la corrida nueva | `MRP_EJECUTAR` | `POST /api/mrp/ejecutar` |
| Alertas | Marcar como leídas | `NOTIFICACIONES_CONSULTAR` | `PATCH /api/notificaciones/...` |
| Empresas (Super Admin) | **Aprobar o rechazar** pagos por QR o transferencia (alta o cambio de plan) y **suspender o reactivar** empresas, con motivo | Super Admin | `PATCH /api/saas/superadmin/tenants/{id}/...` |

## Escaneo

- `mobile_scanner` (CameraX + ML Kit incluido en la app, sin depender de Google Play Services): lee
  códigos de barras 1D (EAN, Code 128, Code 39…) y QR. El valor leído se busca por **código exacto**
  del artículo.
- Vibra al leer y al fallar; linterna y cambio de cámara.
- **Desde una foto**: lee el código de una imagen de la galería con el mismo motor (etiquetas
  fotografiadas, cámaras sin enfoque o emuladores sin cámara real).
- Si no hay cámara, falta el permiso o la etiqueta está dañada, la pantalla lo explica y permite
  **escribir el código** (campo sin autocorrección ni sugerencias del teclado).
- Movimientos: escanear el artículo, elegir almacén (y ubicación opcional), tipo (entrada, salida,
  ajuste + / −), cantidad y motivo. Muestra la existencia actual y no deja sacar más de lo disponible;
  al registrar muestra el saldo resultante y queda listo para el siguiente artículo.

## Guía de ayuda

El punto 7 del enunciado pide un manual de usuario y un agente de guía en el celular. El manual está
en [docs/manual-usuario/](../../manual-usuario/README.md); la app lo lleva en la pestaña **Ayuda** de
la barra inferior (y en la tarjeta **¿Dudas? Pregúntale al asistente** del inicio).

Desde el 30/10/2026 la pestaña pregunta primero al **asistente del servidor**
(`POST /api/ayuda/preguntar` con `canal: movil`), que redacta con IA si hay clave y respeta nivel,
permisos y plan vigente; si no hay conexión, responde la guía local de abajo. Detalle en
[ayuda/asistente-del-manual.md](../ayuda/asistente-del-manual.md). La respuesta lleva la etiqueta
**Respuesta con IA** o, si la tarea no está al alcance, el motivo (**No disponible para tu nivel**,
**Tu rol no tiene este permiso**, **No incluido en tu plan**). Las preguntas sugeridas pasan a otra
línea si no caben (no se cortan como un Chip).

La guía local:

- El usuario escribe o elige una pregunta ("¿cómo registro una entrada?", "olvidé mi contraseña") y la
  guía responde con los pasos del manual. Si la tarea es de la app, el botón **Abrir…** lleva a esa
  pantalla; si es de la web, la respuesta lo marca **En la web**. **Todos los temas** lista lo que
  sabe responder.
- Los temas están en `mobile/assets/guia.json` (no en el código de cada pantalla): título,
  preguntas de ejemplo, palabras clave, pasos, pantalla de destino, permisos, módulo del plan y
  alcance (`empresa`, `admin`, `plataforma`, `gestion` o `todos`).
- `lib/guia.dart` empareja la pregunta sin tildes, mayúsculas ni signos, por raíz de palabra
  ("registro" con "registrar", "pedidos" con "pedido"; dos palabras de cuatro letras del mismo largo,
  como "logo" y "logs", no cuentan como la misma). Gana el tema que explica más palabras de la
  pregunta; a igual cobertura, cada palabra suma según cuántos temas usan esa clave (una clave que
  distingue un tema vale más que "crear") y un punto más si aparece en el título o en las preguntas
  de ejemplo. Sin una clave que distinga el tema, la guía dice que no encontró respuesta en vez de
  inventarla. Es el mismo criterio que el asistente del servidor.
- `mobile/assets/guia.json` y `backend/src/main/resources/ayuda/movil.json` deben ser idénticos
  (`guia_sincronizada_test.dart` falla si difieren): edita el primero y cópialo sobre el segundo.
- Solo responde sobre lo que el usuario puede hacer: mismo criterio que el menú (nivel, claim
  `permisos` del JWT y módulos del plan). Un almacenero no recibe los pasos para crear pedidos ni
  usuarios; el Super Admin solo los de la plataforma.

## Seguridad

- La sesión (token, usuario, apariencia de la empresa y apariencia propia) se guarda en el
  almacenamiento cifrado del dispositivo (`flutter_secure_storage`: AES-GCM con llave en el Android Keystore), nunca en texto
  plano; `allowBackup="false"`.
- Al abrir la app se descarta el token vencido (claim `exp`); si el servidor responde 401 (token
  revocado o usuario desactivado) la sesión se cierra y se vuelve al inicio de sesión.
- Cerrar sesión revoca el token en el servidor (`POST /api/auth/logout`).
- HTTP sin cifrar solo hacia el propio equipo (`127.0.0.1`, `localhost`, `10.0.2.2`); la nube va por
  HTTPS.
- Cada operación queda en la bitácora de auditoría como cualquier otra petición a la API.

## Personalización

Tras iniciar sesión (y al volver al inicio) la app lee `GET /api/tenant/ui-config` y aplica lo que la
empresa configuró en la web: color primario (botones, **Escanear y registrar**), color del menú
(fondo de la cabecera), modo predeterminado, nombre (`nombreEmpresa`) y logotipo
(`GET /api/tenant/ui-config/logo`). El Super Admin usa el azul noche de la plataforma.

Cada persona elige su apariencia en **Ajustes** (**Como la empresa**, **Claro**, **Oscuro** o **Según
el teléfono**; para el Super Admin, **Predeterminado**). Se guarda en el teléfono y en la cuenta
(`PUT /api/auth/me/preferencias`), así que la web y la app comparten la elección. La barra de estado
del teléfono usa íconos claros u oscuros según el color de la cabecera (`estiloBarraSobre`), y su
franja queda fija con ese color aunque el inicio se desplace.

## Ejecutar

```bash
cd mobile
flutter pub get
flutter test
flutter run                 # con un teléfono o emulador conectado
flutter build apk --release --split-per-abi   # APK de distribución: apunta a la nube
```

La app **no pide servidor**: se fija al compilar (`servidorApi` en `lib/servicios/sesion.dart`). Las
compilaciones de depuración apuntan a `http://127.0.0.1:8080` y las de release a la nube. Para un APK
de release contra otro backend (por ejemplo, el local para probar en un teléfono):

```bash
flutter build apk --release --split-per-abi --dart-define=API_URL=http://127.0.0.1:8080
```

En el emulador o en un teléfono por USB se expone el backend local con:

```bash
adb reverse tcp:8080 tcp:8080
```

> La nube (`main`) todavía no tiene el Sprint Especial: el APK de distribución sirve cuando
> `staging-main` llegue a producción.

Notas para MEmu (x86_64):

- Instalar el APK de su arquitectura: `flutter build apk --debug --split-per-abi` y luego
  `app-x86_64-debug.apk`. Con el APK universal, MEmu elige la ABI ARM y algunas librerías nativas no
  cargan.
- Su cámara virtual no entrega imagen; para probar la lectura se usa **Desde una foto** con una
  etiqueta copiada a la galería (`adb push etiqueta.png /sdcard/Pictures/`).
- `android/gradle.properties` desactiva la compilación incremental de Kotlin: en Windows falla cuando
  la caché de pub y el proyecto están en discos distintos.

## Pruebas

- `test/modulos_test.dart`: visibilidad por rol, permiso y plan (almacenero, Admin, plan sin el
  módulo, Super Admin) y lectura del token (permisos y vencimiento).
- `test/login_test.dart`: inicio de sesión sin elegir servidor, validación de campos y la hoja
  **¿Olvidaste tu contraseña?**. Corre en 800×600: con un `ConstrainedBox` el formulario medía mal su
  altura en pantallas anchas (la hoja quedaba 20 px corta); el ancho máximo va como margen lateral.
- `test/tema_test.dart`: la elección propia manda sobre el modo de la empresa, colores y nombre desde
  `ui-config`, barra de estado legible sobre la cabecera, **Predeterminado** para el Super Admin y
  ningún texto del tema bajo 12 sp (`labelSmall` de Material 3 mide 11 sp; se sube a 12).
- `test/guia_sincronizada_test.dart`: `guia.json` y el `movil.json` del servidor son idénticos.
- `test/formularios_test.dart`: el pedido no se registra sin cliente ni productos, y detección de pagos
  por verificar (alta o cambio de plan) en la consola de empresas.
- `test/guia_test.dart`: normalización y raíces, respuestas a preguntas escritas de otra forma, sin
  respuesta inventada, filtrado por rol, plan y nivel, sugerencias de la bienvenida, cada tema de
  `guia.json` completo y con una pantalla que existe, y la pantalla **Ayuda** respondiendo con pasos y
  el botón **Abrir Movimientos**.
- Probado en MEmu (Android 9) contra el backend local con tres perfiles:

  | Perfil | Ve | Probado |
  |---|---|---|
  | Admin (plan Avanzado) | Movimientos, Existencias, Artículos, Pedidos, MRP, Alertas | Existencias, pedidos, corridas con órdenes, alertas; salida de 5 und (24 → 19) con validación de existencia; alta de un artículo, alta y cancelación de un pedido (solo acepta productos terminados) y ejecución del MRP |
  | Almacenero | Movimientos, Existencias, Artículos | Búsqueda y detalle con existencias por almacén |
  | Super Admin | Empresas | Consola con plan, estado, vencimiento y consumo por empresa; aprobación del pago QR de una empresa nueva |

  También: sesión conservada al reabrir la app, cierre de sesión, cámara abierta con permiso concedido y
  lectura de una etiqueta QR desde una foto (ML Kit) que selecciona el artículo.

- Guía **Ayuda** probada en MEmu (28/10/2026) con la empresa de demostración:

  | Perfil | Probado |
  |---|---|
  | Almacenero | Sugerencias de su rol; "¿Cómo registro una entrada?" con **Abrir Movimientos**; "¿cómo creo un pedido?" sin respuesta (su rol no lo permite); **Todos los temas** y un tema **En la web** |
  | Admin (plan Intermedio) | Pregunta escrita "como creo un pedido" con **Abrir Nuevo pedido** y temas relacionados; "como doy acceso a un empleado" responde **Crear un usuario** (**En la web**) |
  | Admin (plan Avanzado, modo oscuro) | Respuesta legible en modo oscuro |
  | Super Admin | Solo temas de la plataforma; "¿Cómo apruebo un pago?" con **Abrir Empresas** |

## Prueba contra la nube (04/11/2026)

TECNO KM4 con el APK 1.2.1 de release, sin `adb reverse`. El inicio de sesión y las lecturas las hizo una persona en el teléfono,
y el resultado se comprobó con los registros de Cloud Run y una captura.

| Qué | Resultado |
|---|---|
| Iniciar sesión con la Admin de Muebles Chiquitanos | `200`, con el inicio cargado en unos 3 s |
| Leer con la cámara una etiqueta de `PT-SIL-002` en la pantalla de un PC (etiqueta con QR y Code 128) | Dos lecturas, `GET /api/articulos?q=PT-SIL-002` con `200`; **Registrar movimiento** abre con la silla tapizada |
| Inicio de sesión con un servidor simulado de 25 s de espera | Avisa a los 4 s que el servidor está despertando y a los 25 s muestra la respuesta |

Sin probar: **Desde una foto** en este teléfono.

## Prueba en un teléfono real (30/10/2026)

TECNO KM4 (Android 15, 720×1600, `arm64-v8a`) por USB, con el APK de release compilado con
`--dart-define=API_URL=http://127.0.0.1:8080` y `adb reverse tcp:8080 tcp:8080` hacia el backend local
(PostgreSQL con `V42`). Capturas con `adb shell screencap`.

| Perfil | Probado | Resultado |
|---|---|---|
| Almacenero | Inicio de sesión sin **Servidor**; inicio con nombre y logo de la empresa; **Ayuda** con IA ("Abrir Movimientos"); modo oscuro y vuelta a **Como la empresa**; **Movimientos** con código escrito (sin registrar); escáner con permiso de cámara | Correcto |
| Super Admin | Inicio de la plataforma (12 empresas, 12 activas, 1 pago por verificar); **Empresas**; **Ayuda** con una tarea de las empresas; **Ajustes** | Corregido: "por atender" no contaba el cambio de plan pendiente y esa empresa quedaba abajo; la sugerencia larga se cortaba; "Basico" sin tilde; la etiqueta decía "rol o plan" cuando el motivo era el nivel; **Como la empresa** no aplica al Super Admin (ahora **Predeterminado**) |
| Admin | Inicio con 6 módulos, **Alertas**, **Planificación MRP** (sin ejecutar), **Ajustes** (la preferencia "Oscuro" elegida en la web llegó al teléfono) | Corregido: "¿cómo creo un usuario para mi equipo?" respondía "No disponible para tu nivel" con el tema del Super Admin; ahora da los pasos de **Crear un usuario** |
| Todos | Teclado abierto en el inicio de sesión; barra de estado | Corregido: hora e íconos oscuros sobre la cabecera azul noche (ahora claros); título "Órdenes del últim…" cortado (ahora **Órdenes MRP** · del último cálculo) |

El aviso "¿Guardar contraseña?" del Gestor de contraseñas de Google se cerró sin guardar ni marcar
**Nunca** (no se cambió ningún ajuste del teléfono). Las cuentas de demostración quedaron con su
apariencia en **Como la empresa** y la app, en la pantalla de inicio de sesión.
