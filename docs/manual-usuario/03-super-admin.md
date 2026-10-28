# 3. Super Admin

El Super Admin administra la plataforma: las empresas clientes, sus planes y pagos, y las cuentas
de plataforma. No entra a los datos de las empresas (artículos, inventario, pedidos): si abre una de
esas pantallas, NexoMRP lo devuelve a su consola.

Su menú tiene tres opciones: **Empresas y suscripciones**, **Usuarios** y **Bitácora**.

## 3.1 Consola de empresas

**Plataforma › Empresas y suscripciones** muestra:

- **Métricas globales**: empresas registradas, empresas en plan Gratis, planes comerciales,
  usuarios del sistema, suscripciones activas, ingreso mensual estimado, suscripciones que vencen en
  los próximos 30 días y empresas registradas en los últimos 30 días.
- Los gráficos **Empresas por plan** y **Suscripciones por estado**.
- La tabla **Empresas**, con su NIT, su administrador, el plan, el estado de la suscripción y los
  recursos usados (usuarios, almacenes y artículos frente a los límites del plan).

Para buscar, escribe en **Buscar** (empresa, NIT o ciudad) o filtra por **Plan** y **Estado**.
**Exportar Excel** y **Exportar PDF** descargan el reporte de la plataforma; **Actualizar** vuelve a
cargar los datos.

## 3.2 Aprobar o rechazar un pago

Cuando una empresa paga por QR o transferencia, su fila muestra el pago por verificar:

- **Alta de una empresa nueva**: la suscripción está pendiente de verificación y aparecen
  **Aprobar comprobante** y **Rechazar comprobante**.
- **Cambio de plan**: aparece el plan pedido con su comprobante, y los botones **Aprobar upgrade** y
  **Rechazar upgrade**.

Para atenderlo:

1. Comprueba en el extracto bancario que el número de transacción y el monto coinciden.
2. Si coinciden, pulsa **Aprobar comprobante** o **Aprobar upgrade** y confirma con **Aprobar**. La
   suscripción queda activa (o la empresa pasa al plan nuevo) y sus usuarios ven los módulos del
   plan.
3. Si no coinciden, pulsa **Rechazar comprobante** o **Rechazar upgrade**, escribe el **Motivo del
   rechazo** y confirma. Si era un cambio de plan, la empresa sigue con su plan anterior.

## 3.3 Suspender o reactivar una empresa

1. En la fila de la empresa pulsa **Suspender** (o **Reactivar** si ya está suspendida).
2. Escribe el **Motivo** y pulsa **Confirmar**.

Mientras está suspendida, los usuarios de la empresa no pueden trabajar: NexoMRP les indica que la
suscripción no está activa.

## 3.4 Cuentas de plataforma

**Usuarios** muestra las **Cuentas de plataforma**. Para dar acceso a otra persona del equipo:

1. Pulsa **Nuevo usuario**.
2. Completa **Nombre**, **Apellido**, **Correo electrónico**, **Contraseña** y **Confirmar
   contraseña** (y el **Teléfono**, si quieres).
3. En **Roles asignados** marca **Super admin**.
4. Pulsa **Crear usuario**.

## 3.5 Bitácora de la plataforma

**Bitácora** funciona igual que la de una empresa ([4.6](04-administrador.md#46-bitácora-de-auditoría)),
pero muestra las operaciones de la plataforma: aprobaciones y rechazos de pagos, suspensiones y
cuentas de plataforma.

## 3.6 En el celular

La app móvil tiene la opción **Empresas** para el Super Admin: la lista con plan, estado,
vencimiento y consumo, y los botones **Aprobar** y **Rechazar** para los pagos por verificar y
**Suspender empresa** o **Reactivar empresa** con su motivo ([11.8](11-app-movil.md#118-empresas-super-admin)).
