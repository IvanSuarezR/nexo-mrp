# 5. Usuarios y roles de trabajo

Un Usuario ve solo las opciones que permiten sus roles y que incluye el plan de su empresa. Puede
tener varios roles: en ese caso suma los permisos de todos.

## 5.1 Roles del sistema

| Rol | Qué puede hacer | Capítulos |
|---|---|---|
| **Almacenero** | Crear, editar y desactivar almacenes y ubicaciones; registrar movimientos; consultar saldos y kárdex; consultar artículos, estructuras (BOM), proveedores y el calendario | [6](06-catalogo-y-compras.md), [7](07-inventario.md), [11](11-app-movil.md) |
| **Comprador** | Registrar y mantener proveedores y los artículos que suministran; consultar artículos, BOM, almacenes, inventario y el calendario | [6](06-catalogo-y-compras.md), [7](07-inventario.md) |
| **Planificador** | Mantener artículos, BOM y pedidos de clientes; consultar el plan maestro; consultar y ejecutar el MRP; ver y exportar reportes; recibir alertas; consultar inventario, almacenes, proveedores y el calendario | [6](06-catalogo-y-compras.md) a [10](10-reportes.md) |
| **Jefe de producción** | Mantener artículos, BOM, pedidos de clientes y el plan maestro (con el ATP); consultar inventario, almacenes, proveedores y el calendario | [6](06-catalogo-y-compras.md), [8](08-produccion.md) |
| **Administrador** | Todo lo anterior y la administración de la empresa (nivel Admin) | [4](04-administrador.md) |

Además, el plan de la empresa debe incluir el módulo: por ejemplo, un Planificador de una empresa
con plan Básico no ve los Reportes aunque su rol lo permita ([2.1](02-registro-y-plan.md#21-planes)).

## 5.2 Roles propios de la empresa

El Admin puede crear roles con otra combinación de permisos ([4.2](04-administrador.md#42-roles-y-permisos)),
por ejemplo un supervisor que solo consulta inventario y reportes, o una persona de diseño con el
permiso **Personalización de la empresa**. Con un rol propio ves el Tablero, tu perfil,
**Configuración** y las opciones que ese rol permite.

> Los reportes del MRP (inventario proyectado y faltantes) necesitan, además de consultar reportes,
> el permiso de consultar el MRP.

## 5.3 Si te falta una opción

1. Revisa en **Mi Perfil** (o en **Configuración › Tu cuenta**) qué roles tienes asignados.
2. Pregúntale al asistente (**Ayuda**) cómo se hace: si la tarea no está a tu alcance, la etiqueta te
   dice si es por tu nivel, por el permiso de tu rol o por el plan
   ([1.11](01-primeros-pasos.md#111-ayuda-el-asistente-del-manual)).
3. Pide al Admin de tu empresa el permiso que necesitas: puede agregarte un rol o crear uno propio.
4. Cierra sesión y vuelve a entrar para que se apliquen los cambios.

Si la opción depende del plan, el Admin debe mejorarlo ([2.4](02-registro-y-plan.md#24-mejorar-el-plan)).
