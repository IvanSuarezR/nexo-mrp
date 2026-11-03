# 3. Super Admin

El Super Admin administra la plataforma: las empresas clientes, sus planes y pagos, sus miembros y
sus bitácoras, y las cuentas de plataforma. No entra a la operación de las empresas (artículos,
inventario, pedidos): si abre una de esas pantallas, NexoMRP lo devuelve a su consola.

Su menú, en el grupo **Plataforma**, tiene **Empresas y suscripciones**, **Bitácoras**, **Usuarios de
plataforma** y **Configuración**.

## 3.1 Consola de empresas

**Plataforma › Empresas y suscripciones** muestra:

- **Indicadores**: empresas registradas, suscripciones activas (y cuántas vencen en 30 días),
  ingreso mensual estimado y pagos por verificar.
- **Pagos por verificar**: las empresas que esperan que apruebes un pago, arriba de todo
  ([3.3](#33-aprobar-o-rechazar-un-pago)).
- **Buscar** (empresa, NIT o ciudad), los filtros de plan y estado, y los gráficos **Empresas por
  plan** y **Suscripciones por estado**.
- La tabla **Empresas**, con su NIT, su administrador, el plan, el estado y el consumo de usuarios,
  almacenes y artículos frente a los límites del plan. **Ver empresa** abre su ficha.

Si ninguna empresa coincide con la búsqueda o los filtros, **Quitar filtros** vuelve a mostrarlas
todas. **Exportar Excel** y **Exportar PDF** descargan el reporte de la plataforma; **Actualizar**
vuelve a cargar los datos.

## 3.2 Ficha de una empresa

**Ver empresa** abre la ficha, con cuatro pestañas (**Empresas y suscripciones**, arriba, vuelve a la
consola):

- **Resumen**: datos de la empresa (NIT, rubro, contacto, correo, teléfono), su administrador, el
  **Consumo frente al plan** y los **Módulos del plan**. Arriba están las acciones de la empresa:
  aprobar o rechazar un pago pendiente, **Suspender** o **Reactivar**.
- **Miembros**: las cuentas de la empresa con su correo, nivel (Admin o Usuario), roles y estado
  ([3.5](#35-miembros-de-una-empresa)).
- **Suscripción**: **Suscripción actual** (plan, periodicidad, desde, vence, último comprobante),
  **Solicitudes de cambio de plan** y el **Historial** de pagos y ajustes. Aquí está **Ajustar
  suscripción** ([3.4](#34-ajustar-la-suscripción)).
- **Bitácora**: lo que pasó en esa empresa, con la clave de la bitácora ([3.7](#37-bitácoras)).

## 3.3 Aprobar o rechazar un pago

Cuando una empresa paga por QR o transferencia, aparece en **Pagos por verificar** (y en su ficha):

- **Alta de una empresa nueva**: la suscripción está pendiente de verificación; los botones son
  **Aprobar pago** y **Rechazar**.
- **Cambio de plan**: aparece el plan pedido con su monto y comprobante; los botones son **Aprobar
  cambio de plan** y **Rechazar**.

Para atenderlo:

1. Comprueba en el extracto bancario que el número de transacción y el monto coinciden.
2. Si coinciden, pulsa **Aprobar pago** o **Aprobar cambio de plan** y confirma. La suscripción
   queda activa (o la empresa pasa al plan nuevo) y sus usuarios ven los módulos del plan.
3. Si no coinciden, pulsa **Rechazar**, escribe el **Motivo del rechazo** y confirma. Si era un
   cambio de plan, la empresa sigue con su plan actual; si era el alta, la suscripción queda
   cancelada.

## 3.4 Ajustar la suscripción

Sirve para cortesías o correcciones: cambia el plan, la periodicidad o la vigencia sin pasar por un
pago.

1. En la ficha de la empresa abre **Suscripción** y pulsa **Ajustar suscripción**.
2. Elige el **Plan** (superior o inferior), la **Periodicidad** (**Mensual** o **Anual**) y la fecha
   en **Vence el**. No puede ser una fecha pasada.
3. Escribe el **Motivo** y pulsa **Guardar ajuste**.

El ajuste queda en el **Historial** de la suscripción como "Ajuste de la plataforma" y en la bitácora
de la plataforma. Si la suscripción estaba vencida y la nueva fecha es futura, vuelve a quedar
activa.

## 3.5 Miembros de una empresa

En la pestaña **Miembros** de la ficha, cada cuenta tiene:

- **Desactivar cuenta**: la persona deja de poder usar NexoMRP de inmediato, también en el celular.
  Pide un motivo.
- **Activar cuenta**: la persona vuelve a entrar con su contraseña.
- **Generar enlace de recuperación**: un enlace de un solo uso (30 minutos) para que defina una
  contraseña nueva, por ejemplo cuando el Admin de la empresa olvidó la suya. **Copiar enlace** y
  envíaselo por un medio seguro. Solo para cuentas activas.

## 3.6 Suspender o reactivar una empresa

1. En la ficha (o en su fila de la consola) pulsa **Suspender** (o **Reactivar** si ya está
   suspendida).
2. Escribe el **Motivo** y confirma.

Mientras está suspendida, los usuarios de la empresa no pueden trabajar: NexoMRP les indica que la
suscripción no está activa.

## 3.7 Bitácoras

**Plataforma › Bitácoras** reúne:

- **Plataforma (Super Admin)**: pagos, suspensiones, ajustes y cuentas de plataforma. Se ve sin clave.
- **Las bitácoras de las empresas** (elige una en la lista o búscala con **Buscar empresa**) y la
  **Caja negra**: se abren con la clave de la bitácora.

Para abrir las de las empresas:

1. Escribe la **Clave de la bitácora** y pulsa **Abrir bitácoras**. Queda abierta 30 minutos; si
   vence, NexoMRP te la vuelve a pedir. **Cerrar** la cierra antes.
2. En **Registros**, filtra por usuario, **Operación** o resultado y revisa quién hizo qué y cuándo.
   Pulsa un registro para ver su detalle completo: usuario, IP, petición, datos enviados y hash.
   **Verificar integridad** comprueba que ningún registro fue alterado.
3. **Caja negra** compara la copia cifrada de la bitácora con la base de datos: **Coinciden**,
   **Diferentes** o **Faltan en la base**. **Comparar de nuevo** repite la comparación.

Una clave incorrecta no abre nada y el intento queda en la bitácora de la plataforma. La pestaña
**Bitácora** de la ficha de una empresa funciona igual.

## 3.8 Cuentas de plataforma

**Usuarios de plataforma** muestra las cuentas del equipo de NexoMRP. Para dar acceso a otra persona
del equipo:

1. Pulsa **Nuevo usuario**.
2. Completa **Nombre**, **Apellido**, **Correo electrónico**, **Contraseña** y **Confirmar
   contraseña** (y el **Teléfono**, si quieres).
3. En **Roles asignados** marca **Super admin**.
4. Pulsa **Crear usuario**.

## 3.9 Configuración y ayuda

**Configuración** tiene tu apariencia (**Predeterminado**, **Claro**, **Oscuro** o **Según el
dispositivo**) y tu cuenta ([1.10](01-primeros-pasos.md#110-configuración-y-modo-oscuro)). **Ayuda**
responde con los pasos de tus tareas de plataforma; si preguntas por una tarea de las empresas, te
explica que la hace un usuario de la empresa ([1.11](01-primeros-pasos.md#111-ayuda-el-asistente-del-manual)).

## 3.10 En el celular

La app móvil tiene la opción **Empresas** para el Super Admin: la lista con plan, estado,
vencimiento y consumo (primero las que esperan un pago por verificar), los botones **Aprobar** y
**Rechazar** para los pagos y **Suspender empresa** o **Reactivar empresa** con su motivo
([11.8](11-app-movil.md#118-empresas-super-admin)). El ajuste de la suscripción, los miembros y las
bitácoras se manejan en la web.
