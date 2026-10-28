# 11. App móvil

La app de Android lleva NexoMRP al almacén y a la planta: se escanean los códigos de los artículos
con la cámara en vez de escribirlos, y se registran movimientos y pedidos en el lugar. Usa la misma
cuenta y los mismos permisos que la web.

## 11.1 Qué tiene el celular que no tiene la web

- **Escaneo** de códigos de barras y QR con la cámara, o desde una foto de la etiqueta.
- **Linterna** y cambio de cámara para leer en lugares oscuros.
- **Vibración** al leer un código, al registrar y cuando algo falla.
- Registro de entradas, salidas y ajustes en el mismo almacén, con la existencia a la vista.
- La sesión queda guardada **cifrada** en el teléfono; si el Admin desactiva tu usuario, la app
  vuelve al inicio de sesión.
- La guía **Ayuda**, que responde cómo hacer cada tarea ([11.9](#119-ayuda-la-guía-de-la-app)).

## 11.2 Iniciar sesión

1. Instala el APK que te entregue el administrador y abre **NexoMRP**.
2. Escribe tu **Correo** y tu **Contraseña** (los mismos de la web).
3. Revisa el **Servidor**. La flecha del campo ofrece **Nube** (el servicio en internet) o **Equipo
   local** (un servidor en la misma computadora, para pruebas).
4. Toca **Iniciar sesión**.

La app recuerda la sesión hasta que la cierras o vence. Toma los colores y el modo claro u oscuro
que tu empresa eligió en la web.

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

1. En el inicio toca **Movimientos**.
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

## 11.8 Empresas (Super Admin)

El Super Admin solo ve **Empresas**: la cantidad de empresas, las activas y las que necesitan
atención, y cada empresa con su NIT, plan, estado, vencimiento y consumo.

- Si una empresa tiene un pago por verificar, toca **Aprobar** (y confirma) o **Rechazar** (con el
  motivo).
- **Más acciones** (⋮) ofrece **Suspender empresa** o **Reactivar empresa**, con su motivo.

## 11.9 Ayuda: la guía de la app

La guía responde preguntas sobre cómo usar NexoMRP con los pasos de este manual.

1. En el inicio toca **Ayuda** (o el ícono **?** de arriba).
2. Toca una de las preguntas sugeridas o escribe la tuya, por ejemplo "¿cómo registro una
   entrada?" o "olvidé mi contraseña", y toca el botón de enviar.
3. La guía muestra los pasos. Si la tarea se hace en la app, el botón **Abrir…** te lleva a esa
   pantalla; si se hace en la web, la respuesta lo indica con **En la web**.
4. **Todos los temas** (ícono de lista, arriba) muestra todo lo que la guía sabe responder.

La guía solo habla de lo que tu rol y el plan de tu empresa permiten: un almacenero recibe los pasos
de movimientos y existencias, y no los de crear pedidos o usuarios.

## 11.10 Cerrar sesión

En el inicio toca el ícono de salida (arriba a la derecha) y confirma con **Salir**. La sesión se
anula también en el servidor.
