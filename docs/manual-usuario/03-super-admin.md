# 3. Super Admin

El Super Admin administra la plataforma: las empresas clientes y sus miembros, los planes y sus
módulos, los pagos, los ajustes, las bitácoras y las cuentas de plataforma. No entra a la operación de
las empresas (artículos, inventario, pedidos): si abre una de esas pantallas, NexoMRP lo devuelve a su
consola.

Su menú, en el grupo **Plataforma**, tiene **Empresas**, **Planes**, **Pagos**,
**Bitácoras**, **Usuarios de plataforma**, **Ajustes de la plataforma** y **Configuración**.

## 3.1 Consola de empresas

**Plataforma › Empresas** muestra:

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

**Crear una empresa con su Admin**

1. Pulsa **Nueva empresa**.
2. Completa **Razón social**, **NIT**, **Rubro**, **Ciudad** y el contacto de la empresa.
3. Elige el **Plan**, la **Periodicidad** y, si quieres, la fecha en **Vence el** (vacío: según la
   periodicidad; el plan gratuito no vence).
4. Completa el **Administrador de la empresa**: **Nombre**, **Apellido**, **Correo** y **Contraseña
   inicial** (al menos 8 caracteres). Con ellos entra a la web y a la app.
5. Escribe el **Motivo** (queda en el historial) y pulsa **Crear empresa**. No pasa por un pago: sirve
   para clientes atendidos en persona o cortesías. Se abre su ficha.

## 3.2 Ficha de una empresa

**Ver empresa** abre la ficha, con cuatro pestañas (**Empresas**, arriba, vuelve a la
consola):

- **Resumen**: datos de la empresa (NIT, rubro, contacto, correo, teléfono), su administrador, el
  **Consumo frente al plan** y los **Módulos del plan**. Arriba están las acciones de la empresa:
  **Editar datos** (razón social, NIT, rubro, ciudad, teléfono y correo), aprobar o rechazar un pago
  pendiente, **Suspender** o **Reactivar**.
- **Miembros**: las cuentas de la empresa con su correo, nivel (Admin o Usuario), roles y estado
  ([3.5](#35-miembros-de-una-empresa)).
- **Suscripción**: **Suscripción actual** (plan, periodicidad, desde, vence, último comprobante),
  **Solicitudes de cambio de plan** y el **Historial** de pagos y ajustes. Aquí está **Ajustar
  suscripción** ([3.4](#34-ajustar-la-suscripción)).
- **Bitácora**: lo que pasó en esa empresa, con la clave de la bitácora ([3.7](#37-bitácoras)).

## 3.3 Aprobar o rechazar un pago

**La tarjeta no pasa por aquí**: Stripe confirma el cobro y el plan se activa solo. Con QR o
transferencia el banco no avisa a NexoMRP, así que hay dos formas de trabajar, que se eligen en
[Ajustes](#312-ajustes-de-la-plataforma) con **Aprobar QR y transferencia automáticamente**:

- **Encendido** (como viene): el comprobante activa el plan al momento y queda en **Pagos** como
  "Comprobante aprobado solo", para que lo confirmes con tu extracto. Si no aparece, suspende la empresa
  desde su ficha.
- **Apagado**: el pago espera tu aprobación, como se explica a continuación.

Con la aprobación automática apagada, una empresa que paga por QR o transferencia aparece en **Pagos por
verificar** (y en su ficha):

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

La pestaña **Miembros** de la ficha lista las cuentas de la empresa.

**Crear o corregir una cuenta**

1. Pulsa **Nuevo miembro**, o **Editar** en una cuenta.
2. Completa **Nombre**, **Apellido**, **Correo** y **Teléfono**. Al crear, escribe la **Contraseña
   inicial**; al editar, **Contraseña nueva** es opcional (déjala vacía para no cambiarla).
3. Marca sus **Roles**: los de sistema y los que creó la empresa. Debe tener al menos uno.
4. Pulsa **Crear miembro** o **Guardar cambios**. Una cuenta nueva cuenta contra el límite de usuarios del
   plan; si no hay cupo, ajusta la suscripción.

Además, cada cuenta tiene:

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

## 3.9 Planes

**Plataforma › Planes** muestra cada plan con su precio, límites, módulos y cuántas empresas lo usan.

1. Pulsa **Nuevo plan** o **Editar** en un plan.
2. Cambia la **Descripción**, el **Precio mensual** y el **Precio anual** (en 0 se cobran doce meses), y
   los **Límites** de usuarios, almacenes y artículos (vacío: ilimitado).
3. Marca los **Módulos** que incluye. NexoMRP avisa si falta uno necesario: por ejemplo, el MRP necesita
   el plan maestro.
4. **Respaldos automáticos** y **Visible en el catálogo**: un plan retirado lo conservan las empresas que
   ya lo tienen, pero nadie nuevo puede elegirlo. Debe quedar un plan gratuito en el catálogo.
5. Pulsa **Guardar plan**.

El cambio vale de inmediato en la API para las empresas de ese plan; sus menús se actualizan al volver a
entrar.

## 3.10 Pagos

**Plataforma › Pagos** lista los cobros y decisiones de todas las empresas: pagos con tarjeta,
comprobantes aprobados solos, aprobaciones, rechazos, ajustes y altas desde la consola. **Buscar** filtra
por empresa o comprobante, y **Solo comprobantes por revisar en el extracto** deja solo los aprobados
solos.

## 3.11 Bitácoras: dónde están

- **Admin de una empresa**: **Administración › Bitácora**.
- **Super Admin**: **Plataforma › Bitácoras** o la pestaña **Bitácora** de la ficha de una empresa
  ([3.7](#37-bitácoras)). La bitácora de la plataforma se ve sin clave; las de las empresas y la caja
  negra piden la **Clave de la bitácora**.

## 3.12 Ajustes de la plataforma

**Plataforma › Ajustes de la plataforma** se aplica al guardar, sin desplegar:

- **Cobros**: **Aprobar QR y transferencia automáticamente**, y el **Banco**, **Número de cuenta** y
  **Titular de la cuenta** que ven las empresas al pagar.
- **Registro y soporte**: **Registro público de empresas** (apagado, solo tú las creas) y el **Correo de
  soporte**.
- **Aviso para todas las empresas**: un texto que todos ven arriba de la pantalla, **Informativo** o
  **Alerta**, y que cada persona puede cerrar. Vacío, no se muestra.
- **Servicios conectados**: si están activos los pagos con tarjeta, el asistente con IA, el correo, el
  almacenamiento, la copia cifrada de la bitácora y los respaldos automáticos. Sus claves viven en los
  secretos del despliegue: aquí se ven, no se cambian.

## 3.13 Configuración y ayuda

**Configuración** tiene tu apariencia (**Predeterminado**, **Claro**, **Oscuro** o **Según el
dispositivo**) y tu cuenta ([1.10](01-primeros-pasos.md#110-configuración-y-modo-oscuro)). **Ayuda**
responde con los pasos de tus tareas de plataforma; si preguntas por una tarea de las empresas, te
explica que la hace un usuario de la empresa ([1.11](01-primeros-pasos.md#111-ayuda-el-asistente-del-manual)).

## 3.14 En el celular

La app móvil tiene **Empresas**, **Pagos** y **Planes** para el Super Admin: crear una empresa, ver y
editar sus miembros, aprobar o rechazar pagos, suspender o reactivar, encender la aprobación automática y
ver los planes ([11.8](11-app-movil.md#118-empresas-super-admin)). El ajuste de la suscripción, la edición
de planes, los demás ajustes y las bitácoras se manejan en la web.
