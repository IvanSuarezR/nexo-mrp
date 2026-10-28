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

Ejemplos: el `ALMACENERO` ve Movimientos, Existencias y Artículos; una empresa en plan Gratis no ve
Pedidos ni MRP aunque el rol tenga el permiso. El servidor vuelve a validar todo en cada petición: el
menú solo evita mostrar lo que igual sería rechazado.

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
en [docs/manual-usuario/](../../manual-usuario/README.md); la app lo lleva en la opción **Ayuda** del
inicio (tarjeta al pie y botón **?** de la barra):

- El usuario escribe o elige una pregunta ("¿cómo registro una entrada?", "olvidé mi contraseña") y la
  guía responde con los pasos del manual. Si la tarea es de la app, el botón **Abrir…** lleva a esa
  pantalla; si es de la web, la respuesta lo marca **En la web**. **Todos los temas** lista lo que
  sabe responder.
- Los temas están en `mobile/assets/guia.json` (no en el código de cada pantalla): título,
  preguntas de ejemplo, palabras clave, pasos, pantalla de destino, permisos, módulo del plan y
  alcance (`empresa`, `admin`, `plataforma`, `gestion` o `todos`).
- `lib/guia.dart` empareja la pregunta sin tildes, mayúsculas ni signos, por raíz de palabra
  ("registro" con "registrar", "pedidos" con "pedido"). Cada palabra suma según cuántos temas usan
  esa clave (una clave que distingue un tema vale más que "crear") y un punto más si aparece en el
  título o en las preguntas de ejemplo. Sin una clave que distinga el tema, la guía dice que no
  encontró respuesta en vez de inventarla. No usa un modelo de IA ni sale a internet.
- Solo responde sobre lo que el usuario puede hacer: mismo criterio que el menú (nivel, claim
  `permisos` del JWT y módulos del plan). Un almacenero no recibe los pasos para crear pedidos ni
  usuarios; el Super Admin solo los de la plataforma.

## Seguridad

- La sesión (token, usuario, servidor y apariencia) se guarda en el almacenamiento cifrado del
  dispositivo (`flutter_secure_storage`: AES-GCM con llave en el Android Keystore), nunca en texto
  plano; `allowBackup="false"`.
- Al abrir la app se descarta el token vencido (claim `exp`); si el servidor responde 401 (token
  revocado o usuario desactivado) la sesión se cierra y se vuelve al inicio de sesión.
- Cerrar sesión revoca el token en el servidor (`POST /api/auth/logout`).
- HTTP sin cifrar solo hacia el propio equipo (`127.0.0.1`, `localhost`, `10.0.2.2`); la nube va por
  HTTPS.
- Cada operación queda en la bitácora de auditoría como cualquier otra petición a la API.

## Personalización

Tras iniciar sesión la app lee `GET /api/tenant/ui-config` y aplica el color primario y el modo
claro u oscuro que la empresa configuró en la web.

## Ejecutar

```bash
cd mobile
flutter pub get
flutter test
flutter run                 # con un teléfono o emulador conectado
flutter build apk --release # APK que apunta por defecto a la nube
```

Las compilaciones de depuración apuntan a `http://127.0.0.1:8080`; en el emulador o en un teléfono
por USB se expone el backend local con:

```bash
adb reverse tcp:8080 tcp:8080
```

La dirección del servidor se puede cambiar en la pantalla de inicio de sesión (Nube o equipo local).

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
- `test/login_test.dart`: inicio de sesión y validación de campos.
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
