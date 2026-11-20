# HU-45 y HU-46 — Recibir compras en el celular y avisos push

Ramas `feature/sp3-hu46-notificaciones-push` (push, backend y app) y `feature/sp3-hu45-recepcion-movil` (recepción, app 1.3.0).
Migración `V60__dispositivos_push.sql`. Probado en el teléfono del equipo (TECNO, Android) contra el backend local.

## HU-45 Recibir compras escaneando

Módulo **Recibir compras** del celular (permiso `COMPRAS_RECIBIR`, plan con `PROVEEDORES`; el Almacenero lo tiene).

1. La lista muestra las órdenes aprobadas o recibidas en parte, con la fecha de entrega y las marcas *Atrasada* y *Recibida en parte*.
2. En la orden se elige el **Almacén que recibe** y se toca **Escanear** (o **Escribir** el código). Si el código no es de la orden,
   o ya se recibió completo, el teléfono vibra y lo dice.
3. Se abre la hoja del artículo con lo pendiente: se corrige la **Cantidad recibida** y, si se controla por lote, el **Lote** y la
   **Fecha de vencimiento**; **Anotar**. **Recibir todo** anota lo pendiente de los artículos sin lote (respeta lo ya anotado).
4. **Registrar recepción** crea la recepción en el servidor (la misma API que la web) y avisa si la orden quedó completa o abierta.

## HU-46 Avisos push

Antes no había ningún aviso fuera de la pantalla, y las alertas solo llegaban a los roles llamados *Administrador* o
*Planificador*. Ahora:

- **Firebase Cloud Messaging (API HTTP v1)**. La app pide el permiso de Android y registra el token del teléfono en la cuenta
  (**Ajustes › Avisos en este teléfono › Recibir avisos**); al cerrar sesión lo quita, y el teléfono deja de recibir los avisos de
  esa persona. **Enviar un aviso de prueba** comprueba la cadena completa.
- **Quién recibe**: por permiso, no por nombre de rol (las empresas crean roles propios): quien tiene `NOTIFICACIONES_CONSULTAR` y
  el permiso del tema, para que cada aviso llegue a quien puede abrir lo que avisa: `INVENTARIO_CONSULTAR` para el stock bajo y los
  lotes, `MRP_CONSULTAR` para el resumen de la corrida, `COMPRAS_APROBAR` para *Compra por aprobar*. Desde el 20/11 (`V65`) el
  Almacenero, el Comprador y el Jefe de producción también ven alertas (antes solo el Administrador y el Planificador).
- **Qué llega al teléfono**: quiebres de stock (con 12 horas de silencio por artículo), **un solo resumen por corrida oficial del
  MRP** (no una notificación por excepción: antes eran decenas), compras por aprobar, lotes por vencer y anomalías. El detalle de
  cada excepción sigue en **Alertas**.
- Con la app abierta, el aviso aparece abajo con **Ver**, que abre las alertas; se cierra solo.
- El token de acceso a FCM sale de la cuenta de servicio de Cloud Run (servidor de metadatos); en desarrollo, de
  `gcloud auth print-access-token` (`PUSH_TOKEN_ACCESO`). Sin `FCM_PROYECTO` los avisos push quedan apagados y todo lo demás sigue igual.

### `google-services.json` se versiona

`mobile/android/app/google-services.json` (proyecto Firebase `grupo8-mrp-895d3`, paquete `bo.edu.uagrm.nexomrp_movil`) **está en
git a propósito**: la app no compila sin él y no es un secreto. Trae identificadores públicos que viajan dentro del APK; lo que
protege el envío es la cuenta de servicio del backend, que nunca sale de Google Cloud. El despliegue lee de ese archivo el
`FCM_PROYECTO`. Buena práctica pendiente: en la consola de Google Cloud, restringir esa clave de API a la app Android
(paquete `bo.edu.uagrm.nexomrp_movil` y huella SHA-1 del certificado con que se firma el APK).

## Arreglos que salieron al probar en el teléfono

| Qué se veía | Causa y arreglo |
|---|---|
| Al volver de recibir, la lista seguía con lo anterior | `setState(() => _futuro = futuro)` devolvía un Future y, en depuración, Flutter no redibujaba. Afectaba a todas las listas que se recargan. |
| El aviso con la app abierta tapaba **Cerrar sesión** y no se iba | En Flutter reciente un aviso con acción queda fijo; ahora se cierra solo (`persist: false`). |
| Selector de fecha y textos de accesibilidad en inglés | Faltaba la localización de Material: la app usa español de Bolivia. |
| El total de **Stock disponible** desbordaba la tarjeta | Se redondea a dos decimales y se achica si no cabe. |
| "Critica" sin tilde y "0.2 unidades" en el aviso de stock | Severidad con tilde en la web y la app; cifras bolivianas y la unidad del artículo ("0,15 rll"). |

## App 1.3.1 (20/11/2026, tras probar contra la nube)

| Qué se veía | Arreglo |
|---|---|
| Una orden que sale del MRP lleva el mismo artículo en varias líneas, una por semana, y la app las mostraba idénticas ("CP-PAT-003 · pendiente 100 und" tres veces) | Cada fila dice **Para el** dd/mm/aaaa y la hoja, **Línea para el**; al escanear se abre la que se necesita antes y no está anotada |
| Volver atrás con artículos anotados los perdía sin preguntar | **Descartar lo anotado**, con **Volver** para seguir |
| Los avisos en la barra de estado eran un cuadrado blanco | Ícono propio en silueta (la "N" de NexoMRP, `ic_notificacion`) y el azul de la marca (`default_notification_color`) |
| "Lo que llega de los proveedores, escane…" cortado en el inicio | "Escanea lo que llega del proveedor" |

Probado en el teléfono con la app de depuración contra el backend local (con `PUSH_TOKEN_ACCESO` de gcloud):
aviso de prueba con la app abierta (aviso abajo con **Ver**) y cerrada (bandeja de Android, canal `nexomrp_alertas`, con
la "N"); resumen de la corrida MRP-20261120-131057 (34 excepciones, un solo aviso); **Compra por aprobar: OC-2026-0005**
en el teléfono de Rosa al enviarla Carla; al cerrar sesión se borra el registro del teléfono; recepción de dos líneas
del mismo artículo, una por semana. En producción, la app 1.3.0 inicia sesión, lista y abre las órdenes y anota (sin
registrar); el envío push desde la nube queda listo con el permiso de Firebase dado el 20/11, pero no se probó en el
teléfono porque requiere iniciar sesión allí.

## App 1.3.2: avisos para todas las cuentas, sin pasos a mano

Pedido del Scrum Master: el permiso debe aparecer como en cualquier app, y los avisos deben estar en los Ajustes de todos.

- Al iniciar sesión, la app registra el teléfono con cualquier cuenta (antes, solo si el rol veía alertas). En Android 13 o más
  el sistema pregunta una vez si NexoMRP puede mostrar notificaciones; en Android 12 o menos ya están permitidas (el teléfono
  del equipo es Android 11: no pregunta y el registro ocurre solo).
- **Avisos en este teléfono** aparece en los Ajustes de todas las cuentas. Si el plan no incluye avisos, lo dice; si el rol no
  ve alertas, explica que el administrador puede darle el permiso.
- El backend acepta el registro y el aviso de prueba de cualquier cuenta (`isAuthenticated()`); lo que llega lo siguen
  decidiendo los permisos.
- `V65__avisos_para_todos_los_roles.sql` da `NOTIFICACIONES_CONSULTAR` y `_EDITAR` al Almacenero, el Comprador y el Jefe de
  producción. Es `V65` y no `V62` (el número reservado de HU-46) porque en producción ya estaba aplicada `V63`.

En producción (20/11, 14:44, app 1.3.2 publicada): Luis inició sesión, el servidor registró el teléfono solo y el aviso de prueba
llegó por Firebase con la app abierta y cerrada, enviado con la cuenta de servicio de Cloud Run.

Probado antes en el teléfono contra el backend local, con la app instalada de cero: Luis (Almacenero) quedó registrado al entrar, sin
tocar nada; no recibió el resumen de una corrida MRP (no ve el MRP) y sí **Stock bajo: MP-ESP-002**; Mónica (rol propio sin
alertas) ve la sección con la explicación y recibe el aviso de prueba.

## App 1.3.3: el aviso con la app abierta, el Super Admin y prueba por roles

- **Con la app abierta**, Firebase entrega el aviso a la app y Android no lo muestra; antes salía como un mensaje abajo. Ahora
  `MainActivity` lo pone en la bandeja y arriba de la pantalla (mismo canal, ícono y color), sin dependencias nuevas
  (`flutter_local_notifications` exige compilar con el SDK 37). Tocarlo abre **Alertas**; al Super Admin, **Pagos** o
  **Empresas**.
- **Al cerrar sesión** se quitan de la bandeja los avisos de esa cuenta: quien entre después no los ve.
- **Super Admin**: recibe **Pago por verificar** (una empresa pagó con QR o transferencia y falta aprobarlo, al registrarse o
  al mejorar de plan) y **Empresa nueva**. Su teléfono se registra en `/api/saas/superadmin/dispositivos`, sin empresa
  (`V66__avisos_del_super_admin.sql` deja `id_empresa` vacío); el servicio `AvisosPlataforma` avisa a todas las cuentas
  activas de la plataforma.

Probado en el teléfono contra el backend local, un rol por vez, con la app abierta salvo donde se indica:

| Cuenta | Aviso | Resultado |
|---|---|---|
| Luis, Almacenero | Stock bajo: SE-PUE-001 | Llegó arriba con la app abierta; tocarlo abre Alertas |
| Luis | Lote por vencer: MP-BAR-001 · B-PRUEBA-01 (vence en 10 días) | Llegó con la revisión de vencimientos |
| Ana, Planificadora | Corrida MRP-20261120-151008: 34 excepciones | Llegó arriba con la app abierta (modo oscuro) |
| Ana | Consumo fuera de lo normal: MP-TEL-001 | Llegó al detectar anomalías |
| Rosa, Administradora | Compra por aprobar: OC-2026-0006 | Llegó; al cerrar sesión la bandeja quedó vacía |
| Carla, Compradora | Stock bajo: MP-TAJ-001 | Llegó |
| Marco, Jefe de producción | Stock bajo: CP-REG-001 | Llegó; el resumen del MRP no (no ve el MRP) |
| Super Admin | Empresa nueva: Carpintería El Cedro 745 | Llegó al registrarse una empresa en el plan Gratis |
| Super Admin | Pago por verificar: Muebles Don Pedro 814 (Básico, 19,00 BOB por QR) | Llegó con la aprobación automática apagada; tocarlo abre Pagos |

Un mismo artículo hace sonar el teléfono una vez cada 12 horas por persona (el aviso igual queda en Alertas): por eso una
segunda salida de MP-TAJ-001 no volvió a sonar en el teléfono de Marco.

## Datos y API

Tabla `dispositivo_push` (token, plataforma, usuario, empresa). `/api/notificaciones/dispositivos`: `POST` registra, `POST /quitar`
lo borra, `GET` lista los del usuario y `POST /prueba` envía el aviso de prueba.

## Pruebas y verificación

- `NotificacionPushIntegrationTest`, `FcmEnviadorPushTest`; en la app, `compras_test.dart`, `vista_remota_test.dart`,
  `modulos_test.dart`, `formato_test.dart` y `guia_test.dart` (39 pruebas).
- En el teléfono: recepción de OC-2026-0001 en tres partes (con lote del barniz), código ajeno, cantidad mayor que lo pendiente,
  sin almacén, lista vacía, modo oscuro. Push: aviso de prueba con la app abierta y cerrada, resumen de la corrida
  MRP-20261120-024853 (35 excepciones en un solo aviso) y quiebre de MP-HIL-001, comprobados en la bandeja de Android
  (`dumpsys notification`, canal `nexomrp_alertas`).
- En producción (20/11/2026): el backend arranca con los avisos activos en `grupo8-mrp-895d3`. Para que Firebase acepte los
  envíos, la cuenta de servicio de Cloud Run necesita el rol de envío en ese proyecto; el comando está en
  [deploy-gcp.md](../../despliegue/deploy-gcp.md#servicio-de-ia-y-avisos-push-sprint-3).
