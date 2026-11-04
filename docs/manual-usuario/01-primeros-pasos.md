# 1. Primeros pasos

## 1.1 Qué necesitas

- Un navegador actualizado: Chrome, Edge o Firefox. Para dictar consultas por voz en Reportes usa
  Chrome o Edge.
- Tu correo y tu contraseña. Los crea el administrador de tu empresa; si eres quien registra la
  empresa, los eliges al registrarte ([capítulo 2](02-registro-y-plan.md)).
- Para trabajar en planta o en el almacén, un teléfono Android con la app
  ([capítulo 11](11-app-movil.md)).

## 1.2 Iniciar sesión

1. Abre la dirección de NexoMRP y pulsa **Iniciar sesión** (arriba a la derecha de la página de
   inicio).
2. Escribe tu **Correo electrónico** y tu **Contraseña**.
3. Deja marcado **Recordarme** solo si la computadora es tuya: la sesión sigue abierta aunque cierres el
   navegador, hasta 8 horas. Sin marcarlo, la sesión se cierra al cerrar la pestaña.
4. Pulsa **Iniciar sesión**.

Entrarás al **Tablero** de tu empresa; el Super Admin entra a su consola de empresas. En una
computadora, la pantalla muestra la foto del almacén con el logo de NexoMRP a la izquierda; en el
celular solo verás la tarjeta del formulario. **Volver al inicio**, arriba a la izquierda, te lleva a la
página de inicio con la información de NexoMRP y sus planes; **Crear una cuenta**, debajo del botón,
registra una empresa nueva ([capítulo 2](02-registro-y-plan.md)).

> Después de 5 intentos fallidos la cuenta se bloquea 15 minutos. Si no recuerdas la contraseña,
> recupérala en vez de seguir probando: recuperarla también desbloquea la cuenta.

## 1.3 Recuperar la contraseña

1. En la pantalla de inicio de sesión pulsa **¿Olvidaste tu contraseña?**.
2. Si la página dice que se enviará un correo, escribe tu **Correo electrónico** y pulsa **Enviar
   instrucciones**. Por seguridad, el mensaje es el mismo exista o no la cuenta. Abre el correo que te
   llega (revisa también el correo no deseado) y entra al enlace.
3. Si la página dice que tu empresa no envía correos, pide el enlace al administrador de tu empresa:
   lo genera en **Administración › Usuarios** ([4.1](04-administrador.md#41-usuarios)). Si quien
   olvidó la contraseña es el Admin, el enlace lo genera el equipo de NexoMRP.
4. El enlace sirve una sola vez y vence en 30 minutos. Al abrirlo verás **Define tu contraseña
   nueva**: escribe la **Nueva contraseña** (mínimo 8 caracteres) y repítela en **Confirmar
   contraseña**.
5. Pulsa **Cambiar contraseña**. Cuando veas "Tu contraseña fue actualizada", inicia sesión con la
   nueva, en la web y en la app.

## 1.4 La pantalla principal

- **Menú lateral** (izquierda): las opciones están agrupadas en General, Administración, Productos y
  BOM, Compras, Inventarios, Producción, Motor MRP e Informes. Solo aparecen las que permiten tus
  roles y el plan de tu empresa. El botón ☰ de la barra superior lo contrae o lo despliega.
- **Buscador** (arriba): busca usuarios, artículos y estructuras.
- **Ayuda** (arriba a la derecha): abre el asistente del manual ([1.11](#111-ayuda-el-asistente-del-manual)).
- **Luna o sol**: cambia entre modo oscuro y claro, y lo recuerda en tu cuenta
  ([1.10](#110-configuración-y-modo-oscuro)).
- **Campana**: muestra las alertas sin leer. **Marcar todas** las da por leídas y **Ver centro de
  notificaciones** abre la bandeja completa ([1.7](#17-notificaciones-y-alertas)).
- **Tu nombre** (arriba a la derecha): abre **Mi Perfil**, **Configuración**, el interruptor **Modo
  oscuro** y **Cerrar sesión**. La tarjeta con tu nombre al pie del menú lleva a tu perfil, y su ícono
  de salida cierra la sesión.
- Cada empresa elige sus colores, su logotipo, el idioma y la disposición del menú
  ([4.5](04-administrador.md#45-personalización)), así que tu pantalla puede verse distinta a las de
  este manual.

## 1.5 El tablero

**General › Tablero** resume la actividad de tu empresa con tarjetas que dependen de tus permisos:
artículos registrados, artículos bajo su punto de reorden, movimientos del mes, movimientos de
inventario por día y actividad reciente. El Admin ve además los usuarios por rol y los usuarios
recientes. **Actualizar** vuelve a cargar los datos.

## 1.6 Mi perfil

1. Pulsa tu nombre (arriba a la derecha) › **Mi Perfil**.
2. Pulsa **Editar perfil**.
3. Cambia tu **Nombre**, **Apellido** o **Teléfono**. El correo solo lo cambia el administrador de tu
   empresa.
4. Para cambiar la contraseña, escribe la **Nueva contraseña** y repítela en **Confirmar
   contraseña**. Déjalas vacías para conservar la actual.
5. Pulsa **Guardar cambios**.

## 1.7 Notificaciones y alertas

NexoMRP avisa de dos situaciones:

- **Stock bajo**: después de un movimiento, un artículo quedó en su punto de reorden o por debajo
  (advertencia) o por debajo de su stock de seguridad (crítica).
- **Excepción MRP**: el cálculo MRP detectó algo que requiere atención, como una orden que debió
  liberarse antes ([capítulo 9](09-mrp.md)).

Para revisarlas:

1. Abre **General › Notificaciones**, o la campana › **Ver centro de notificaciones**.
2. Filtra por **Tipo**, **Severidad** (Informativa, Advertencia o Crítica), fechas **Desde** y
   **Hasta**, o marca **Mostrar solo no leídas**, y pulsa **Aplicar**. **Limpiar** quita los filtros.
3. Pulsa **Marcar leída** en una alerta, o **Marcar todas como leídas**.
4. En **Preferencias**, activa o desactiva cada tipo de alerta y pulsa **Guardar preferencias**.

## 1.8 Cerrar sesión

Pulsa tu nombre › **Cerrar sesión**, o el ícono de salida al pie del menú. La sesión queda anulada
también en el servidor. Cierra siempre la sesión en computadoras compartidas.

## 1.9 Niveles de usuario

| Nivel | Qué hace | Dónde se explica |
|---|---|---|
| **Super Admin** | Administra la plataforma: empresas, planes, pagos y cuentas de plataforma. No ve los datos de las empresas. | [Capítulo 3](03-super-admin.md) |
| **Admin** | Administra su empresa: plan y pagos, usuarios, roles, configuración, bitácora y respaldos. Tiene todos los permisos de los módulos de su plan. | [Capítulos 2](02-registro-y-plan.md) y [4](04-administrador.md) |
| **Usuario** | Trabaja en los módulos que le permiten sus roles. | [Capítulo 5](05-usuario.md) |

## 1.10 Configuración y modo oscuro

**Configuración** (en el menú lateral, o tu nombre › **Configuración**) la tienen todos los niveles:

- **Apariencia**: elige **Como la empresa** (el modo que eligió tu empresa; para el Super Admin se
  llama **Predeterminado**), **Claro**, **Oscuro** o **Según el dispositivo** (sigue el modo de tu
  computadora o teléfono). Solo cambia tu pantalla, no la de tu equipo, y se guarda en tu cuenta: la
  web y la app móvil usan la misma elección.
- **Voz del asistente**: la **Voz** y la **Velocidad** con que el asistente de reportes lee sus respuestas;
  **Probar voz** la deja oír. Las voces son de cada dispositivo, así que se guarda en este navegador.
- **Tu cuenta**: tu nombre, correo, nivel y roles.
- **Personalización de la empresa**: si tu rol puede personalizar, el botón **Abrir personalización**
  lleva a los colores, el logotipo y el menú de la empresa ([4.5](04-administrador.md#45-personalización)).
- **¿Dudas sobre cómo hacer algo?**: abre el asistente del manual.

Para cambiar rápido entre claro y oscuro, usa la luna o el sol de la barra superior, o el interruptor
**Modo oscuro** del menú de tu nombre.

## 1.11 Ayuda: el asistente del manual

El botón **Ayuda** de la barra superior abre el asistente, que responde con los pasos de este manual:

1. Escribe tu pregunta como se la harías a un compañero, por ejemplo "¿Cómo registro una entrada?", y
   pulsa Enter, o toca una de las preguntas sugeridas (primero salen las de la pantalla que tienes
   abierta).
2. El asistente responde con los pasos y, si la tarea tiene una pantalla, con **Ir a la pantalla**.
   Puedes seguir preguntando ("¿y para editarlo?"): recuerda la conversación.
3. **Todos los temas** (ícono de lista) muestra lo que puedes consultar; **Nueva conversación** empieza
   de cero.

Solo te explica lo que tu nivel, tus roles y el plan de tu empresa permiten. Si preguntas por algo
que no está a tu alcance, la respuesta lleva una etiqueta con el motivo y te dice a quién pedirlo:

| Etiqueta | Qué significa |
|---|---|
| **No disponible para tu nivel** | La tarea es de otro nivel: del Admin de tu empresa, o del equipo de NexoMRP |
| **Tu rol no tiene este permiso** | El Admin puede asignarte un rol con ese permiso |
| **No incluido en tu plan** | El Admin puede mejorar el plan ([2.4](02-registro-y-plan.md#24-mejorar-el-plan)) |

Si la plataforma tiene configurado un modelo de inteligencia artificial, el encabezado del asistente
dice **Con IA** y las respuestas se redactan a partir del manual; si no, verás los pasos tal cual. En
el celular el asistente está en la pestaña **Ayuda** ([11.9](11-app-movil.md#119-ayuda-el-asistente-de-la-app)).
