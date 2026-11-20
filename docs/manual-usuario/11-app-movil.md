# 11. App móvil

La app de Android lleva NexoMRP al almacén y a la planta: se escanean los códigos de los artículos
con la cámara en vez de escribirlos, y se registran movimientos y pedidos en el lugar. Usa la misma
cuenta, los mismos permisos y la misma apariencia que la web.

## 11.1 Qué tiene el celular que no tiene la web

- **Escaneo** de códigos de barras y QR con la cámara, o desde una foto de la etiqueta.
- **Linterna** y cambio de cámara para leer en lugares oscuros.
- **Vibración** al leer un código, al registrar y cuando algo falla.
- Registro de entradas, salidas y ajustes en el mismo almacén, con la existencia a la vista.
- **Recibir compras** escaneando cada artículo que llega del proveedor ([11.11](#1111-recibir-compras)).
- **Avisos** en el teléfono aunque la app esté cerrada: quiebres de stock, el resumen de cada corrida
  MRP y las compras por aprobar ([11.12](#1112-avisos-en-el-teléfono)).
- La sesión queda guardada **cifrada** en el teléfono; si el Admin desactiva tu usuario, la app
  vuelve al inicio de sesión.
- La pestaña **Ayuda**, un asistente que responde cómo hacer cada tarea ([11.9](#119-ayuda-el-asistente-de-la-app)).

## 11.2 Iniciar sesión y el inicio

1. Instala el APK que te entregue el administrador y abre **NexoMRP**.
2. Escribe tu **Correo** y tu **Contraseña** (los mismos de la web). No hay que elegir servidor: la
   app ya sabe a cuál conectarse.
3. Toca **Iniciar sesión**.

Si olvidaste la contraseña, toca **¿Olvidaste tu contraseña?**: la app te explica cómo conseguir el
enlace de recuperación (te lo da el Admin de tu empresa, o lo pides en la web) y luego entras con la
contraseña nueva ([1.3](01-primeros-pasos.md#13-recuperar-la-contraseña)).

La app recuerda la sesión hasta que la cierras o vence. Al entrar ves el **Inicio**:

- **Cabecera** con el logotipo, el nombre y el color de tu empresa, tu nombre, tu nivel y tus roles.
  La campana muestra las alertas sin leer.
- **Resumen**: cifras según tu rol, por ejemplo **Stock disponible**, **Alertas sin leer**, **Pedidos
  activos** u **Órdenes MRP** del último cálculo. Toca una cifra para abrir su pantalla.
- **Escanear y registrar** (si puedes registrar movimientos): abre **Movimientos** listo para
  escanear.
- **Tus módulos**: las opciones que tu rol y el plan de tu empresa permiten.
- **¿Dudas? Pregúntale al asistente**: abre la Ayuda.

Abajo está la barra con **Inicio**, **Ayuda** y **Ajustes**. Desliza hacia abajo en el Inicio para
actualizar las cifras.

## 11.3 Escanear un código

1. Toca **Escanear** en **Artículos**, en **Existencias**, en **Movimientos** o al agregar un
   producto a un pedido.
2. Apunta al código de barras o QR dentro del recuadro. Al leerlo, el teléfono vibra y la app sigue
   con ese artículo.
3. Con poca luz, toca **Linterna**; **Cambiar cámara** usa la otra cámara.
4. Si la etiqueta está dañada, toca **Escribir el código**. Si tienes una foto de la etiqueta, toca
   **Desde una foto**.

La primera vez, Android pide permiso para usar la cámara. Si lo negaste, actívalo en los ajustes del
teléfono o usa **Escribir el código**.

## 11.4 Registrar un movimiento

1. En el inicio toca **Escanear y registrar** (o **Movimientos**).
2. Toca **Escanear** y apunta a la etiqueta, o **Escribir** para poner el código.
3. Elige el **Almacén** y, si quieres, la **Ubicación**. Debajo aparece la existencia actual.
4. Elige el tipo: **Entrada**, **Salida**, **Ajuste +** o **Ajuste −**.
5. Escribe la **Cantidad** y el **Motivo** y toca **Registrar**.

La app no deja sacar más de lo que hay. Al registrar muestra la existencia que quedó y queda lista
para el siguiente artículo.

## 11.5 Existencias y artículos

- **Existencias**: busca un artículo (o escanéalo) y filtra por almacén con los botones de arriba.
  Desliza hacia abajo para actualizar.
- **Artículos**: busca por código o descripción, o toca **Escanear**. Al tocar un artículo ves su
  ficha y sus existencias por almacén; **Registrar movimiento** abre el movimiento con ese artículo.
- **Nuevo artículo** (botón **+**, si tu rol puede crear artículos): **Código** (puedes leerlo con
  la cámara), **Descripción**, **Tipo**, **Comprado** o **Fabricado**, **Unidad de medida** y
  **Plazo de entrega (días)**; luego **Registrar artículo**. Si escaneas un código que no existe, la
  app ofrece registrarlo.

## 11.6 Pedidos

- Toca **Pedidos** y filtra por estado con los botones de arriba. Toca un pedido para ver su detalle.
- **Nuevo pedido**: escribe el **Cliente**, elige la **Entrega comprometida**, toca **Agregar
  artículo** (búscalo o escanéalo y escribe la cantidad) y toca **Registrar pedido**. Queda
  confirmado.
- **Cancelar pedido**: en el detalle de un pedido en borrador o confirmado, toca el ícono de cancelar
  y confirma.

## 11.7 Planificación MRP y alertas

- **Planificación MRP**: lista las corridas, la más reciente primero. **Ejecutar MRP** lanza una
  corrida nueva (si tu rol puede ejecutarla). Al tocar una corrida ves sus **Órdenes planificadas**
  y sus **Excepciones**.
- **Alertas**: activa **Solo no leídas** para ver las pendientes. Toca una alerta para marcarla como
  leída, o el ícono de arriba para marcarlas todas.

**Preguntar** (plan Avanzado) responde como lo haría tu equipo: "¿Qué me falta comprar esta semana?", "¿Cuánto hay de
barniz?", "¿Qué pedidos están atrasados?". Escribe la pregunta o díctala con el micrófono del teclado y toca
**Preguntar**. La respuesta dice cuántos hay y muestra los primeros; para exportar, usa Reportes en la web.

En **Planificación MRP**, quien puede ejecutar el MRP mantiene pulsada una orden para **Liberar la orden**,
**Cancelar la orden** o **Reabrir la orden**.

## 11.8 Empresas (Super Admin)

**Nueva empresa** crea una empresa con su Admin sin pasar por un pago. Al tocar una empresa se abren sus
miembros: **Nuevo miembro**, **Editar** y **Desactivar cuenta** o **Activar cuenta**. **Pagos** lista los
cobros de todas las empresas y tiene el interruptor **Aprobar QR y transferencia automáticamente**. **Planes**
muestra el precio, los límites y las empresas de cada plan; se editan en la web.


El Super Admin ve en el Inicio las cifras de la plataforma (**Empresas**, **Activas** y **Pagos por
verificar**; cada pago por verificar y cada empresa nueva le llegan también como aviso al teléfono,
[11.12](#1112-avisos-en-el-teléfono)) y la opción **Empresas**: la cantidad de empresas, las activas y las **por atender**
(con un pago por verificar o una suscripción que no está activa), y cada empresa con su NIT, plan,
estado, vencimiento y consumo. Las que esperan algo de ti aparecen primero.

- Si una empresa tiene un pago por verificar, toca **Aprobar** (y confirma) o **Rechazar** (con el
  motivo).
- **Más acciones** (⋮) ofrece **Suspender empresa** o **Reactivar empresa**, con su motivo.

El ajuste de la suscripción, la edición de los planes y las bitácoras se manejan en la web
([capítulo 3](03-super-admin.md)).

## 11.9 Ayuda: el asistente de la app

El asistente responde preguntas sobre cómo usar NexoMRP con los pasos de este manual.

1. Toca **Ayuda** en la barra de abajo (o **¿Dudas? Pregúntale al asistente** en el inicio).
2. Toca una de las preguntas sugeridas o escribe la tuya en **Escribe tu pregunta**, por ejemplo
   "¿cómo registro una entrada?" u "olvidé mi contraseña", y toca el botón de enviar.
3. El asistente muestra los pasos. Si la tarea se hace en la app, el botón **Abrir…** te lleva a esa
   pantalla; si se hace en la web, la respuesta lo indica.
4. **Todos los temas** (ícono de lista, arriba) muestra todo lo que el asistente sabe responder.

Con conexión, y si la plataforma tiene un modelo de IA configurado, la respuesta lleva la etiqueta
**Respuesta con IA** y entiende preguntas de seguimiento. Sin conexión, la app responde con su guía
guardada en el teléfono.

El asistente solo explica lo que tu nivel, tu rol y el plan de tu empresa permiten. Si la tarea no
está a tu alcance, la etiqueta dice el motivo: **No disponible para tu nivel**, **Tu rol no tiene este
permiso** o **No incluido en tu plan**, y la respuesta dice a quién pedirla.

## 11.10 Ajustes y cerrar sesión

**Ajustes** (barra de abajo) muestra tu nombre, correo, nivel y roles, y:

- **Apariencia**: **Como la empresa** (el modo que eligió tu empresa; para el Super Admin,
  **Predeterminado**), **Claro**, **Oscuro** o **Según el teléfono**. Solo cambia tu pantalla y se
  guarda en tu cuenta, así que la web usa la misma elección.
- **Avisos en este teléfono**, en todas las cuentas: **Recibir avisos**, que se enciende al entrar, y **Enviar un
  aviso de prueba** ([11.12](#1112-avisos-en-el-teléfono)).
- **Cambiar mi contraseña**: se cambia en la web, en tu nombre › **Mi Perfil** › **Editar perfil**;
  la app usará la nueva.
- **Cerrar sesión**: toca y confirma con **Salir**. La sesión se anula también en el servidor.

## 11.11 Recibir compras

**Recibir compras** (con permiso para recibir y el plan con Proveedores; el Almacenero lo tiene) lista las
órdenes de compra aprobadas que esperan mercadería, con su entrega y las marcas **Atrasada** y **Recibida
en parte**.

1. Toca la orden y elige el **Almacén que recibe**.
2. Toca **Escanear** y apunta a la etiqueta de cada artículo que llegó (o **Escribir** su código). Si el
   código no es de la orden, o ya se recibió completo, el teléfono vibra y te lo dice. Una orden que sale del
   MRP puede traer el mismo artículo en varias líneas, una por semana: cada fila dice **Para el** qué fecha, y
   al escanear se abre primero la que se necesita antes y que todavía no anotaste.
3. En la hoja del artículo corrige la **Cantidad recibida** (viene con lo pendiente). Si se controla por
   lote, escribe el **Lote** y, si tiene, la **Fecha de vencimiento**. Toca **Anotar**: la fila queda con ✓
   y lo que recibes. Tocar una fila la corrige.
4. Si llegó todo, **Recibir todo** anota lo pendiente de los artículos sin lote (los que llevan lote se
   anotan uno por uno).
5. Escribe **Observaciones** si hace falta y toca **Registrar recepción**. La mercadería entra al almacén y
   la app te dice si la orden quedó completa o sigue abierta.

Si vuelves atrás con artículos anotados sin registrar, la app pregunta **Descartar lo anotado**: **Volver**
te deja seguir donde estabas.

## 11.12 Avisos en el teléfono

Los avisos se encienden solos al iniciar sesión, con cualquier cuenta, como en cualquier app. En Android 13 o
más, la primera vez el teléfono pregunta si NexoMRP puede mostrar notificaciones: toca **Permitir**. En
Android 12 o menos no pregunta: ya están permitidas.

El teléfono te avisa aunque la app esté cerrada, y te llega lo de tu rol: los quiebres de stock y los lotes
por vencer si ves el inventario (el almacén, compras, producción); un resumen de cada corrida oficial del MRP
(cuántas excepciones dejó) si ves el MRP; las compras por aprobar si las apruebas; y las anomalías que
encuentra la inteligencia artificial. El detalle queda en **Alertas**.

En **Ajustes › Avisos en este teléfono** puedes apagarlos o tocar **Enviar un aviso de prueba**, que llega en
unos segundos. Si tu rol no tiene el permiso de ver alertas, ahí mismo te lo dice: el administrador puede
dártelo en **Roles y permisos**.

El aviso aparece igual con la app abierta o cerrada: arriba de la pantalla y en la bandeja del teléfono. Tocarlo
abre **Alertas** (al Super Admin, **Pagos** o **Empresas**). Si no llega, revisa que el teléfono no esté en
**No molestar** y que la app tenga permiso de notificaciones. Al cerrar sesión, el teléfono deja de recibir tus
avisos.

**El Super Admin** también recibe avisos, los de la plataforma: **Pago por verificar** cuando una empresa paga con
QR o transferencia y falta aprobarlo, y **Empresa nueva** cuando una empresa se registra. Se encienden igual al
iniciar sesión, y su **Enviar un aviso de prueba** está en los mismos Ajustes.

