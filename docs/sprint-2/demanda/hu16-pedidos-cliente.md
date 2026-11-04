# Sprint 2 · HU-16 Registro de pedidos de clientes

> **Responsable original:** Yavita Cardozo Jose Daniel (Sp2-01 / Sp2-02).
> **Integración (Fase 1):** livi. Se alineó el módulo `demand` al esquema autoritativo
> `pedido_cliente` de `V14__sprint2_5_saas.sql` / `docs/base-de-datos/db2.5.txt` y se le añadió multi-tenant.

| Tarea Jira | Descripción | Estado |
|---|---|---|
| Sp2-01 | Modelar pedido de cliente, detalle de productos y fecha comprometida | Hecha |
| Sp2-02 | Implementar el CRUD de pedidos con validaciones de cantidad, producto y fecha | Hecha |
| Sp2-03 | Listado y formulario de pedidos en Angular | Pendiente (ruta *placeholder* en `main`/`ev-H`) |
| Sp2-04 | Pruebas de registro, edición, cancelación y consulta | Pendiente |

## 0. Nota de integración

La propuesta original de Sp2-01/02 definía una tabla `pedido_cliente` propia
(`cliente_nombre`, `cliente_contacto`, `fecha_registro`, `creado_en`, estados `FIRME`/`CANCELADO`).
Al integrar sobre `ev-H` se detectó que **`V14__sprint2_5_saas.sql` ya crea `pedido_cliente` y
`pedido_cliente_detalle`** con el esquema de `docs/base-de-datos/db2.5.txt`, y que la tabla `mrp_pegging` referencia
`pedido_cliente(id_pedido)`. Para no duplicar/romper el esquema se **alineó el código Java a V14**:

- Columnas canónicas: `id_empresa`, `codigo_pedido`, `cliente`, `fecha_emision`,
  `fecha_comprometida`, `estado` (5 valores) en la cabecera; `id_pedido_detalle` en el detalle.
- Se añadió **multi-tenant** (`id_empresa` + filtrado por `TenantContext`).
- La migración pasó a ser `V15__sprint2_pedidos_cliente.sql` y **solo siembra los permisos**
  del módulo `PEDIDOS` (las tablas ya existen por V14).

## 1. Archivos del módulo (`bo.edu.uagrm.nexomrp.demand`)

| Archivo | Tarea | Descripción |
|---|---|---|
| `EstadoPedido.java` | Sp2-01 | Enum `BORRADOR`, `CONFIRMADO`, `EN_PRODUCCION`, `COMPLETADO`, `CANCELADO` (igual al CHECK de V14). |
| `PedidoCliente.java` | Sp2-01 | Entidad de `pedido_cliente` (cabecera), con `id_empresa`. |
| `PedidoClienteDetalle.java` | Sp2-01 | Entidad de `pedido_cliente_detalle` (línea: producto + cantidad). |
| `PedidoClienteRepository.java` | Sp2-02 | `JpaRepository` + `findConDetalleById`, `buscar` y `existsByIdEmpresaAndCodigoPedidoIgnoreCase`, todos acotados al tenant. |
| `PedidoClienteDtos.java` | Sp2-02 | Records de petición y respuesta, con validaciones Jakarta. |
| `PedidoClienteService.java` | Sp2-02 | Reglas de negocio, tenant y validaciones. |
| `PedidoClienteController.java` | Sp2-02 | Endpoints REST bajo `/api/pedidos-clientes`. |
| `db/migration/V15__sprint2_pedidos_cliente.sql` | Integración | Siembra permisos `PEDIDOS` (tablas ya creadas por V14). |

## 2. Decisiones de diseño

- **El cliente es texto dentro del pedido** (`cliente` obligatorio, máx. 150). No existe entidad
  `Cliente` ni CRUD de clientes. El contacto no se persiste (no está en el esquema de V14).
- **Código de pedido:** `codigo_pedido` es obligatorio y único por empresa
  (`uq_pedido_empresa_codigo`). Se puede enviar en la petición; si se omite, el servicio lo genera
  (`PED-<año>-<número>`, por ejemplo `PED-2026-0082`).
- **Estados (5):** `BORRADOR`, `CONFIRMADO`, `EN_PRODUCCION`, `COMPLETADO`, `CANCELADO`.
  Un pedido nuevo nace `CONFIRMADO`.
- **La cancelación es lógica** con `DELETE /api/pedidos-clientes/{id}` → estado `CANCELADO`.
  El pedido no se borra.
- **Solo los pedidos `CONFIRMADO` (firmes) son demanda** para el MPS (HU-17), agrupados por
  producto y período según `fecha_comprometida`.
- **Al editar se envía el pedido completo** y se reemplazan todas sus líneas. No se editan pedidos
  `CANCELADO`.
- **Permisos propios del módulo `PEDIDOS`** (ya no se reutiliza `ARTICULOS`).
- **Multi-tenant:** toda consulta se filtra por `id_empresa` (resuelto desde el JWT `empresaId` o
  la cabecera `X-Tenant-Id`; por defecto el tenant `1`).

## 3. Modelo de datos (idéntico a V14 / db2.5.txt)

### `pedido_cliente`
| Columna | Tipo | Notas |
|---|---|---|
| `id_pedido` | BIGINT identity, PK | |
| `id_empresa` | BIGINT NOT NULL | FK → `empresa`, multi-tenant |
| `codigo_pedido` | VARCHAR(50) NOT NULL | único por empresa |
| `cliente` | VARCHAR(150) NOT NULL | |
| `fecha_emision` | DATE NOT NULL | la fija el servicio (fecha actual de Bolivia) |
| `fecha_comprometida` | DATE NOT NULL | |
| `estado` | VARCHAR(20) NOT NULL | `CONFIRMADO` por defecto; CHECK de 5 valores |

`uq_pedido_empresa_codigo UNIQUE (id_empresa, codigo_pedido)` · índice `(id_empresa, fecha_comprometida)`.

### `pedido_cliente_detalle`
| Columna | Tipo | Notas |
|---|---|---|
| `id_pedido_detalle` | BIGINT identity, PK | |
| `id_pedido` | BIGINT NOT NULL | FK → `pedido_cliente`, `ON DELETE CASCADE` |
| `id_articulo` | BIGINT NOT NULL | FK → `articulo`, `ON DELETE RESTRICT` |
| `cantidad` | NUMERIC(14,4) NOT NULL | `CHECK (cantidad > 0)` |

La relación `PedidoCliente 1—N PedidoClienteDetalle` usa `cascade = ALL` y `orphanRemoval = true`.

## 4. API

Todas las rutas requieren autenticación (`Authorization: Bearer <token>`).

| Método y ruta | Permiso requerido | Éxito | Descripción |
|---|---|---|---|
| `GET /api/pedidos-clientes` | `PERMISO_PEDIDOS_CONSULTAR` | 200 | Lista pedidos con filtros opcionales. |
| `GET /api/pedidos-clientes/{id}` | `PERMISO_PEDIDOS_CONSULTAR` | 200 | Detalle de un pedido con sus líneas. |
| `POST /api/pedidos-clientes` | `PERMISO_PEDIDOS_CREAR` | 201 | Crea un pedido `CONFIRMADO`. |
| `PUT /api/pedidos-clientes/{id}` | `PERMISO_PEDIDOS_EDITAR` | 200 | Edita cabecera y reemplaza las líneas. |
| `DELETE /api/pedidos-clientes/{id}` | `PERMISO_PEDIDOS_CANCELAR` | 204 | Cancela el pedido (baja lógica). |

**Quién puede qué:** los permisos `PEDIDOS` se asignan en `V15` a PLANIFICADOR, ADMINISTRADOR y
JEFE_PRODUCCION.

### Filtros del listado (todos opcionales)
`estado`, `cliente` (texto parcial, sin distinguir mayúsculas), `desde` y `hasta` (fecha
comprometida, `YYYY-MM-DD`, inclusivos). Orden: fecha comprometida ascendente y luego id. Sin
paginación.

### Ejemplo de petición (POST y PUT)
```json
{
  "codigoPedido": "PED-2026-001",
  "cliente": "Ferretería Sur",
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
  "codigoPedido": "PED-2026-001",
  "cliente": "Ferretería Sur",
  "fechaEmision": "2026-10-15",
  "fechaComprometida": "2026-11-05",
  "estado": "CONFIRMADO",
  "lineas": [
    { "id": 12, "idArticulo": 1, "codigoArticulo": "BIC-100", "descripcionArticulo": "Bicicleta",
      "unidadMedida": "und", "cantidad": 10.5000 }
  ]
}
```

## 5. Validaciones y errores

Los errores usan el formato estándar del proyecto (`ApiError`).

| Regla | Dónde | Respuesta |
|---|---|---|
| Cliente obligatorio (máx. 150); código máx. 50 | Bean Validation | 400 |
| Fecha comprometida obligatoria | Bean Validation | 400 |
| Al menos una línea | Bean Validation | 400 |
| Cantidad obligatoria, **mayor a cero** y **máx. 4 decimales** | Bean Validation | 400 |
| Fecha comprometida **no anterior a la fecha de emisión**. Al crear, la emisión es "hoy" en Bolivia; al editar, se compara con la emisión original | Servicio | 400 |
| El artículo existe | Servicio | 404 |
| El artículo está **activo** | Servicio | 400 |
| El artículo es tipo **`PRODUCTO_TERMINADO`** | Servicio | 400 |
| Código de pedido duplicado en la empresa | Servicio | 409 |
| `desde` posterior a `hasta` en el listado | Servicio | 400 |
| Pedido inexistente (o de otra empresa) | Servicio | 404 |
| Editar un pedido `CANCELADO` | Servicio | 409 |
| Cancelar un pedido ya `CANCELADO` | Servicio | 409 |
| Token ausente/inválido / sin permiso | Seguridad | 401 / 403 |

## 6. Notas para quien integre o consuma este módulo

- **Zona horaria:** "hoy" se calcula con `America/La_Paz`, no con la del servidor (Cloud Run en UTC).
- **Filtros sin parámetros nulos:** `PedidoClienteRepository.buscar` nunca recibe nulos; el servicio
  sustituye ausentes por "todos los estados", `%` y el rango `1900-01-01`..`9999-12-31`, evitando
  el error de PostgreSQL por `LIKE` con parámetro nulo sin tipo.
- **Para el MPS (Sp2-06):** tomar solo `CONFIRMADO` y agrupar por artículo y período según
  `fecha_comprometida`; conviene una consulta de agregación propia.
- **Para el frontend (Sp2-03):** la ruta `/pedidos-clientes` existe como *placeholder*; los botones
  de crear/editar/cancelar deben depender de `PEDIDOS_CREAR`, `PEDIDOS_EDITAR` y `PEDIDOS_CANCELAR`.
- **Numeración de migraciones:** `V15` (V14 ya la usa el esquema SaaS). Flyway falla si dos ramas
  crean la misma versión.
- **Perfiles:** `local` usa H2 con `ddl-auto: update` y Flyway off; `postgres` usa Flyway y
  `ddl-auto: validate`, por lo que migración y entidades deben coincidir en nombres y tipos.

## 7. Estado de verificación

- El diseño original (Sp2-01/02) se verificó con JDK 25 + H2 y PostgreSQL 16/17.
- **Tras la alineación al esquema SaaS** el código debe recompilarse y reejecutarse; en el entorno de
  integración actual no hay JDK/Node, por lo que la verificación (`./mvnw verify` con los perfiles
  `test` y `postgres`) queda **pendiente** de ejecutarse en una máquina con toolchain.
- **Pendiente (Sp2-04):** incorporar las pruebas automatizadas definitivas al repositorio.
