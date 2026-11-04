# Consola del Super Admin: empresas, suscripciones, miembros y bitácoras (30/10/2026)

Pedido: que el Super Admin administre a las empresas desde su panel (miembros, bitácoras, todo lo que
haga falta para administrarlas) y pueda modificar la suscripción de cada una. Complementa a la HU-48
(SaaS) y la HU-49 (niveles). Manual de usuario: [capítulo 3](../../manual-usuario/03-super-admin.md).

## Qué ve y qué no

El Super Admin ve **cuentas**, no **operación**. Ve de cada empresa sus datos, su administrador, sus
miembros, su suscripción con el historial de pagos y su bitácora (con la clave); no ve artículos,
inventario, pedidos ni MRP: `PlataformaAccesoInterceptor` sigue negándole esas rutas, y la ficha se
arma con servicios de la plataforma que no pasan por el tenant.

## Lo que se agregó el 04/11/2026

Pedido: "todo lo configurable del mismo proyecto debería estar en el panel de super admin". Código en
`saas/controller/PlataformaController`, `saas/service/PlanAdminService`, `saas/service/AjustesPlataformaService`.

| Ruta | Qué hace |
|---|---|
| `/saas-admin/tenants` › **Nueva empresa** | Crea la empresa con su Admin, sin pago (`nueva-empresa-dialog.ts`); queda `ALTA_PLATAFORMA` en el historial |
| `/saas-admin/empresas/:id` › **Editar datos** | Razón social, NIT, rubro, ciudad, teléfono y correo |
| `/saas-admin/empresas/:id` › **Miembros** | **Nuevo miembro** y **Editar** (`miembro-dialog.ts`): datos, contraseña y roles de esa empresa |
| `/saas-admin/planes` | Precios, límites, módulos y respaldos automáticos; crear y retirar del catálogo (`plan_suscripcion.activo`) |
| `/saas-admin/pagos` | Cobros y decisiones de todas las empresas (`saas_pago_auditoria`, ahora también `PAGO_TARJETA`, `PAGO_COMPROBANTE`, `ALTA_PLATAFORMA`) |
| `/saas-admin/ajustes` | Cobros (aprobación automática, banco, cuenta, titular), registro público, correo de soporte, aviso para todos y estado de los servicios |

| Método y ruta | Qué |
|---|---|
| `GET/POST /api/saas/superadmin/planes`, `PUT .../planes/{id}`, `GET .../planes/modulos` | Planes y módulos. Valida dependencias (el MRP necesita plan maestro, la IA necesita reportes) y que quede un plan gratuito en el catálogo |
| `GET/PUT /api/saas/superadmin/ajustes` | Tabla `plataforma_ajuste` (clave y valor). Sin fila, vale la variable del entorno |
| `GET /api/saas/superadmin/pagos` | Los últimos 300 movimientos |
| `POST /api/saas/superadmin/empresas`, `PUT .../empresas/{id}` | Alta y edición |
| `GET .../tenants/{id}/roles`, `POST .../tenants/{id}/miembros`, `PUT .../miembros/{u}` | Roles de sistema y propios de la empresa, nunca `SUPER_ADMIN`. Cuenta contra el límite del plan |
| `GET /api/saas/plataforma` | **Público**: aviso, registro abierto y correo de soporte |

Los planes ya no dependen del nombre: "gratuito" es precio 0 (`PlanSuscripcion.esGratis`) y "plan superior" es precio
mayor. El nombre es el código y se elige solo al crear. Lo que vive en secretos (claves de Stripe, IA, SMTP, bitácora) se
muestra en **Servicios conectados**, no se edita: una clave no debe pasar por un formulario web.

No se agregó entrar como una empresa (impersonar): contradice que el Super Admin no vea sus datos. Pruebas:
`PlataformaIntegrationTest` y `scripts/verificacion/consola_e2e.mjs`.

El menú dice **Empresas**: "Empresas y suscripciones" no cabía y salía cortado. La página conserva ese título.

## Pantallas

| Ruta | Archivo | Qué hace |
|---|---|---|
| `/saas-admin/tenants` | `features/saas/admin/tenants-dashboard` | Indicadores, **Pagos por verificar** arriba (alta o cambio de plan, con **Aprobar** y **Rechazar**), búsqueda, filtros, gráficos y la tabla con **Ver empresa** y **Suspender**/**Reactivar** |
| `/saas-admin/empresas/:id` | `features/saas/admin/empresa-detalle` | Ficha con pestañas **Resumen**, **Miembros**, **Suscripción** y **Bitácora** |
| `/saas-admin/bitacoras` | `features/saas/admin/bitacoras` | Bitácora de la plataforma y de cada empresa con la clave ([HU-50](../auditoria/hu50-bitacora-de-auditoria.md#bitácoras-de-las-empresas-para-el-super-admin-30102026)) |

Todas usan los tokens del tema (claro, oscuro y color de la plataforma) y caben en 375 px. Los textos
de estado y de plan salen de `saas.models.ts` (`nombrePlan`, `estadoSuscripcion`, `NOMBRE_MODULO`) y
las llamadas, de `saas-api.service.ts`.

## API

| Método y ruta | Qué |
|---|---|
| `GET /api/saas/superadmin/tenants/{id}` | Ficha: datos, administrador, suscripción (`SuscripcionDetalle`), consumo frente a los límites (`UsoRecurso`), módulos, solicitud de cambio pendiente e historial (`MovimientoSuscripcion`) |
| `PUT /api/saas/superadmin/tenants/{id}/suscripcion` | Ajuste sin pago: `{planId, periodicidad: MENSUAL\|ANUAL, fechaFin, motivo}` |
| `GET /api/saas/superadmin/tenants/{id}/miembros` | Cuentas de la empresa |
| `PATCH /api/saas/superadmin/tenants/{id}/miembros/{u}/estado` | `{activo, motivo}` |
| `POST /api/saas/superadmin/tenants/{id}/miembros/{u}/enlace-recuperacion` | Enlace de un solo uso para un miembro (cabecera `Origin` como dirección base si no hay `PASSWORD_RECOVERY_FRONTEND_URL`) |

Controlador: `saas/controller/SuperAdminEmpresaController` (solo `ROLE_SUPER_ADMIN`). Las acciones
de aprobar, rechazar, suspender y reactivar siguen en los endpoints de la HU-48.

### Ajuste de la suscripción

`SaasService.modificarSuscripcion`:

- Acepta un plan superior o inferior, la periodicidad y la fecha de fin; rechaza (400) una fecha
  pasada ("La vigencia debe terminar hoy o después.").
- Si la suscripción estaba `VENCIDA` y la nueva fecha está vigente, vuelve a `ACTIVA`.
- Registra el movimiento en `saas_pago_auditoria` con la acción `AJUSTE_SUPER_ADMIN` y el motivo: aparece
  en el **Historial** como "Ajuste de la plataforma" y en la bitácora de la plataforma.
- Los módulos nuevos se aplican de inmediato: `PlanModuleInterceptor` y el asistente del manual leen
  el plan vigente de la base, no los módulos del token (la web los refresca al recargar).

### Miembros

- `UsuarioService.cambiarEstadoMiembro` solo actúa sobre cuentas de esa empresa (404 si no). Al
  reactivar, limpia los intentos fallidos y el bloqueo. Al desactivar, el acceso se corta de
  inmediato: cada petición valida `tokenVersion` solo para cuentas activas.
- El enlace de recuperación usa `PasswordRecoveryService.generarEnlace` (token de 32 bytes, se guarda
  su SHA-256, vence en 30 minutos, sirve una vez) y sirve aunque el servidor no envíe correos. El Admin
  de una empresa tiene el mismo botón en **Usuarios** (`POST /api/users/{id}/enlace-recuperacion`).

## App móvil

**Empresas** (`mobile/lib/pantallas/empresas.dart`) muestra primero las empresas con un pago por
verificar y luego las que no están activas; "por atender" cuenta las dos cosas (`Empresa.porAtender`).
Aprobar, rechazar, suspender y reactivar se hacen en el teléfono; el ajuste de la suscripción, los
miembros y las bitácoras, en la web.

## Pruebas

`SuperAdminEmpresaIntegrationTest`:

- La ficha muestra la cuenta, el plan, el consumo frente a los límites y los módulos.
- Lista los miembros y puede desactivar y reactivar una cuenta con su motivo.
- Ajusta plan y vigencia sin pago, lo deja en el historial y la empresa ve los módulos nuevos.
- Genera un enlace de recuperación que funciona una vez, aunque no haya correo.
- El Admin de una empresa no usa la consola de la plataforma.
- El Admin genera un enlace de recuperación para una cuenta de su empresa.

Frontend: `tenants-dashboard.spec.ts` (consola y pagos por verificar). App: `formularios_test.dart`
(pago por verificar y "por atender").
