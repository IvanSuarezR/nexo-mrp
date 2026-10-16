# Sprint 2 · HU-16 Registro de pedidos de clientes

> **Responsable:** Yavita Cardozo Jose Daniel
> **Este documento reemplaza a la versión anterior** (que solo cubría Sp2-01) e incorpora Sp2-02.

| Tarea Jira | Descripción | Estado |
|---|---|---|
| Sp2-01 | Modelar pedido de cliente, detalle de productos y fecha comprometida | Hecha |
| Sp2-02 | Implementar el CRUD de pedidos con validaciones de cantidad, producto y fecha | Hecha (este documento) |
| Sp2-03 | Listado y formulario de pedidos en Angular | Pendiente |
| Sp2-04 | Pruebas de registro, edición, cancelación y consulta | Pendiente |

## 1. Archivos del módulo (`bo.edu.uagrm.nexomrp.demand`)

| Archivo | Tarea | Descripción |
|---|---|---|
| `EstadoPedido.java` | Sp2-01 | Enum `FIRME`, `CANCELADO`. |
| `PedidoCliente.java` | Sp2-01 | Entidad de la tabla `pedido_cliente` (cabecera). |
| `PedidoClienteDetalle.java` | Sp2-01 | Entidad de la tabla `pedido_cliente_detalle` (línea: producto + cantidad). |
| `PedidoClienteRepository.java` | Sp2-02 | `JpaRepository` + consultas `findConDetalleById` y `buscar` (filtros). |
| `PedidoClienteDtos.java` | Sp2-02 | Records de petición y respuesta, con validaciones Jakarta. |
| `PedidoClienteService.java` | Sp2-02 | Reglas de negocio y validaciones. |
| `PedidoClienteController.java` | Sp2-02 | Endpoints REST bajo `/api/pedidos-clientes`. |
| `db/migration/V12__sprint2_pedidos_cliente.sql` | Sp2-01 | Migración Flyway con las dos tablas. |

## 2. Decisiones de diseño (aprobadas por el Product Owner)

- **El cliente es texto dentro del pedido** (`clienteNombre` obligatorio, `clienteContacto` opcional). No existe entidad `Cliente` ni CRUD de clientes.
- **Estados:** solo `FIRME` y `CANCELADO`. Un pedido nuevo nace `FIRME`.
- **La cancelación es lógica** y se hace con `DELETE /api/pedidos-clientes/{id}`, igual que el resto del proyecto usa `DELETE` para desactivar. El pedido no se borra.
- **Solo los pedidos `FIRME` son demanda** y los tomará el MPS (HU-17, Sp2-06), agrupándolos por producto y período según `fechaComprometida`.
- **Al editar se envía el pedido completo** y se reemplazan todas sus líneas. Solo se editan pedidos `FIRME`.
- **Permisos reutilizados:** no hay permisos propios de pedidos; se usan los de `ARTICULOS` (ver sección 4).
- **Pronósticos y ATP quedan fuera** del alcance del semestre (Módulo 3 del Alcance Propuesto).

## 3. Modelo de datos

### `pedido_cliente`
| Columna | Tipo | Notas |
|---|---|---|
| `id_pedido` | BIGINT identity, PK | |
| `cliente_nombre` | VARCHAR(150) NOT NULL | |
| `cliente_contacto` | VARCHAR(150) | opcional |
| `fecha_registro` | DATE NOT NULL | la fija el servicio (fecha actual de Bolivia) |
| `fecha_comprometida` | DATE NOT NULL | `CHECK (fecha_comprometida >= fecha_registro)` |
| `estado` | VARCHAR(20) NOT NULL | `FIRME` por defecto; `CHECK IN ('FIRME','CANCELADO')` |
| `creado_en` | TIMESTAMPTZ NOT NULL | |

### `pedido_cliente_detalle`
| Columna | Tipo | Notas |
|---|---|---|
| `id_detalle` | BIGINT identity, PK | |
| `id_pedido` | BIGINT NOT NULL | FK → `pedido_cliente`, `ON DELETE CASCADE` |
| `id_articulo` | BIGINT NOT NULL | FK → `articulo`, `ON DELETE RESTRICT` |
| `cantidad` | NUMERIC(14,4) NOT NULL | `CHECK (cantidad > 0)` |

Índices: `(estado, fecha_comprometida)` en el pedido; `id_pedido` e `id_articulo` en el detalle. La relación `PedidoCliente 1—N PedidoClienteDetalle` usa `cascade = ALL` y `orphanRemoval = true` (mismo patrón que `Bom` / `BomDetalle`).

## 4. API

Todas las rutas requieren autenticación (`Authorization: Bearer <token>`).

| Método y ruta | Permiso requerido | Éxito | Descripción |
|---|---|---|---|
| `GET /api/pedidos-clientes` | `PERMISO_ARTICULOS_CONSULTAR` | 200 | Lista pedidos con filtros opcionales. |
| `GET /api/pedidos-clientes/{id}` | `PERMISO_ARTICULOS_CONSULTAR` | 200 | Detalle de un pedido con sus líneas. |
| `POST /api/pedidos-clientes` | `PERMISO_ARTICULOS_CREAR` | 201 | Crea un pedido `FIRME`. |
| `PUT /api/pedidos-clientes/{id}` | `PERMISO_ARTICULOS_EDITAR` | 200 | Edita cabecera y reemplaza las líneas. |
| `DELETE /api/pedidos-clientes/{id}` | `PERMISO_ARTICULOS_DESACTIVAR` | 204 | Cancela el pedido (baja lógica). |

**Quién puede qué (según la matriz de permisos actual, `V2`):** ADMINISTRADOR, JEFE_PRODUCCION y PLANIFICADOR tienen todos los permisos de `ARTICULOS` y por tanto pueden crear, editar y cancelar pedidos; COMPRADOR y ALMACENERO solo pueden consultarlos.

### Filtros del listado (todos opcionales)
`estado` (`FIRME` o `CANCELADO`), `cliente` (texto parcial, sin distinguir mayúsculas), `desde` y `hasta` (fecha comprometida, formato `YYYY-MM-DD`, ambos inclusivos). Orden: fecha comprometida ascendente y luego id. El listado **no está paginado**, igual que el resto del proyecto.

### Ejemplo de petición (POST y PUT)
```json
{
  "clienteNombre": "Ferretería Sur",
  "clienteContacto": "7000-0000",
  "fechaComprometida": "2026-11-05",
  "lineas": [
    { "idArticulo": 1, "cantidad": 10.5 },
    { "idArticulo": 3, "cantidad": 4 }
  ]
}
```

### Ejemplo de respuesta
```json
{
  "id": 7,
  "clienteNombre": "Ferretería Sur",
  "clienteContacto": "7000-0000",
  "fechaRegistro": "2026-10-15",
  "fechaComprometida": "2026-11-05",
  "estado": "FIRME",
  "creadoEn": "2026-10-15T16:20:11.512Z",
  "lineas": [
    { "id": 12, "idArticulo": 1, "codigoArticulo": "BIC-100", "descripcionArticulo": "Bicicleta",
      "unidadMedida": "und", "cantidad": 10.5000 }
  ]
}
```

## 5. Validaciones y errores

Los errores usan el formato estándar del proyecto (`ApiError`: `timestamp`, `status`, `error`, `message`, `path`, `details`).

| Regla | Dónde | Respuesta |
|---|---|---|
| Cliente obligatorio (máx. 150 caracteres); contacto máx. 150 | Bean Validation | 400, con `details` |
| Fecha comprometida obligatoria | Bean Validation | 400 |
| Al menos una línea | Bean Validation | 400 |
| Cantidad obligatoria, **mayor a cero** y con **máximo 4 decimales** | Bean Validation | 400 |
| Fecha comprometida **no anterior a la fecha de registro**. Al crear, la fecha de registro es "hoy" en Bolivia (puede ser hoy). Al editar, se compara con la fecha de registro original del pedido | Servicio | 400 |
| El artículo existe | Servicio | 404 |
| El artículo está **activo** | Servicio | 400 |
| El artículo es de tipo **`PRODUCTO_TERMINADO`** | Servicio | 400 |
| `desde` no puede ser posterior a `hasta` en el listado | Servicio | 400 |
| Pedido inexistente | Servicio | 404 |
| Editar un pedido `CANCELADO` | Servicio | 409 |
| Cancelar un pedido que ya está `CANCELADO` | Servicio | 409 |
| Token ausente o inválido | Seguridad | 401 |
| Sin el permiso requerido | Seguridad | 403 |

Un mismo producto puede aparecer en varias líneas del pedido; el MPS sumará las cantidades.

## 6. Notas para quien integre o consuma este módulo

- **Zona horaria:** "hoy" se calcula con `America/La_Paz`, no con la zona del servidor. En Cloud Run el servidor está en UTC y, entre las 20:00 y las 24:00 de Bolivia, la fecha del servidor ya sería la del día siguiente; sin esto, un pedido con fecha comprometida igual a hoy sería rechazado por la tarde-noche.
- **Filtros sin parámetros nulos:** `PedidoClienteRepository.buscar` nunca recibe nulos. El servicio sustituye los filtros ausentes por "todos los estados", `%` y el rango de fechas `1900-01-01` a `9999-12-31`. Se evita así el error de PostgreSQL por parámetros nulos sin tipo en `LIKE`.
- **Para el MPS (Sp2-06):** tomar solo pedidos `FIRME`, y agrupar por artículo y por período según `fechaComprometida`. Para sumar por semana conviene agregar una consulta específica de agregación (`GROUP BY`) en el repositorio, en vez de reutilizar el listado.
- **Para el frontend (Sp2-03):** mostrar u ocultar los botones de crear, editar y cancelar según los permisos `ARTICULOS_CREAR`, `ARTICULOS_EDITAR` y `ARTICULOS_DESACTIVAR` del usuario. El formulario solo debe ofrecer artículos activos de tipo producto terminado.
- **Numeración de migraciones:** `V12` porque `V11__hu42_notificaciones.sql` ya existía. Flyway falla si dos ramas crean la misma versión.
- **Perfiles:** `local` usa H2 con `ddl-auto: update` y Flyway desactivado; `postgres` usa Flyway y `ddl-auto: validate`, por lo que migración y entidades deben coincidir en nombres y tipos.
- **Permisos propios (mejora futura):** si más adelante se crean permisos específicos (`PEDIDOS_*`), basta con cambiar las cinco anotaciones `@PreAuthorize` del controlador y agregar la migración que los asigne a los roles.

## 7. Cómo se verificó

- Compilación completa del backend con JDK 25 y Spring Boot 4.1.1.
- Prueba de integración temporal (no incluida todavía en el repositorio) con tres escenarios: flujo completo (crear, consultar, filtrar, editar, cancelar), validaciones y permisos/autenticación. Pasó con H2 y con **PostgreSQL 16**.
- Suite completa del proyecto en verde (37 pruebas) con estos archivos incluidos.
- Migración V12 verificada con PostgreSQL 17.11: Flyway aplicó las 12 migraciones y Hibernate validó el esquema al arrancar con el perfil `postgres`.
- **Pendiente (Sp2-04):** incorporar las pruebas automatizadas definitivas al repositorio.
