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
2. Escribe tu **Correo de trabajo** y tu **Contraseña**.
3. Marca **Recordarme en este equipo** solo si la computadora es tuya.
4. Pulsa **Ingresar a la plataforma**.

Entrarás al **Tablero** de tu empresa; el Super Admin entra a su consola de empresas.

> Después de 5 intentos fallidos la cuenta se bloquea 15 minutos. Si no recuerdas la contraseña,
> recupérala en vez de seguir probando: recuperarla también desbloquea la cuenta.

## 1.3 Recuperar la contraseña

1. En la pantalla de inicio de sesión pulsa **¿Olvidaste tu contraseña?**.
2. Escribe tu **Correo electrónico** y pulsa **Enviar instrucciones**. Por seguridad, el mensaje es
   el mismo exista o no la cuenta.
3. Abre el correo que te llega (revisa también el correo no deseado) y entra al enlace. El enlace
   vence en 30 minutos.
4. Escribe la **Nueva contraseña** (mínimo 8 caracteres) y repítela en **Confirmar contraseña**.
5. Pulsa **Cambiar contraseña**. Cuando veas "Tu contraseña fue actualizada", inicia sesión con la
   nueva.

## 1.4 La pantalla principal

- **Menú lateral** (izquierda): las opciones están agrupadas en General, Administración, Productos y
  BOM, Compras, Inventarios, Producción, Motor MRP e Informes. Solo aparecen las que permiten tus
  roles y el plan de tu empresa. El botón ☰ de la barra superior lo contrae o lo despliega.
- **Buscador** (arriba): busca usuarios, artículos y estructuras.
- **Campana**: muestra las alertas sin leer. **Marcar todas** las da por leídas y **Ver centro de
  notificaciones** abre la bandeja completa ([1.7](#17-notificaciones-y-alertas)).
- **Tu nombre** (arriba a la derecha): abre **Mi Perfil** y **Cerrar sesión**. La tarjeta con tu
  nombre al pie del menú lleva a tu perfil, y su ícono de salida cierra la sesión.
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
