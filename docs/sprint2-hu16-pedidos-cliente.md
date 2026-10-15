# Sprint 2 · HU-16 Registro de pedidos de clientes — Sp2-01 (modelo de datos)

> **Responsable:** Yavita Cardozo Jose Daniel · **Tarea Jira:** Sp2-01 «Modelar pedido de cliente, detalle de productos y fecha comprometida»
> **Estado de este documento:** solo cubre Sp2-01 (modelo de datos). Sp2-02 (CRUD y validaciones), Sp2-03 (pantallas Angular) y Sp2-04 (pruebas) se documentarán al completarse.

## 1. Qué se agregó

Un nuevo paquete de dominio `bo.edu.uagrm.nexomrp.demand` (previsto en `docs/architecture.md` como «demand: pedidos y MPS») con:

| Archivo | Descripción |
|---|---|
| `demand/EstadoPedido.java` | Enum `FIRME`, `CANCELADO`. |
| `demand/PedidoCliente.java` | Entidad de la tabla `pedido_cliente` (cabecera del pedido). |
| `demand/PedidoClienteDetalle.java` | Entidad de la tabla `pedido_cliente_detalle` (línea: producto + cantidad). |
| `demand/PedidoClienteRepository.java` | `JpaRepository` vacío; las consultas con filtros llegan en Sp2-02. |
| `db/migration/V12__sprint2_pedidos_cliente.sql` | Migración Flyway con las dos tablas, restricciones e índices. |

**No se creó ningún endpoint, servicio ni permiso en esta tarea.**

## 2. Decisiones de diseño (aprobadas por el Product Owner)

- **El cliente es texto dentro del pedido** (`cliente_nombre` obligatorio, `cliente_contacto` opcional). No existe entidad `Cliente` ni CRUD de clientes: las tareas del Sprint 2 no lo incluyen.
- **Estados:** solo `FIRME` y `CANCELADO`. Un pedido nuevo nace `FIRME`. La cancelación es lógica: el pedido no se elimina.
- **Solo los pedidos `FIRME` son demanda** y los tomará el MPS (HU-17, tarea Sp2-06), agrupándolos por producto y por período según `fecha_comprometida`.
- **Un pedido puede tener varias líneas**; no hay restricción de unicidad producto-por-pedido (si un producto se repite, el MPS sumará las cantidades).
- **Pronósticos y ATP quedan fuera** del alcance del semestre (Módulo 3 del Alcance Propuesto).

## 3. Modelo de datos

### `pedido_cliente`
| Columna | Tipo | Notas |
|---|---|---|
| `id_pedido` | BIGINT identity, PK | |
| `cliente_nombre` | VARCHAR(150) NOT NULL | |
| `cliente_contacto` | VARCHAR(150) | opcional |
| `fecha_registro` | DATE NOT NULL | por defecto la fecha actual (`@PrePersist`) |
| `fecha_comprometida` | DATE NOT NULL | `CHECK (fecha_comprometida >= fecha_registro)` |
| `estado` | VARCHAR(20) NOT NULL | `FIRME` por defecto; `CHECK IN ('FIRME','CANCELADO')` |
| `creado_en` | TIMESTAMPTZ NOT NULL | `@PrePersist` |

### `pedido_cliente_detalle`
| Columna | Tipo | Notas |
|---|---|---|
| `id_detalle` | BIGINT identity, PK | |
| `id_pedido` | BIGINT NOT NULL | FK → `pedido_cliente`, `ON DELETE CASCADE` |
| `id_articulo` | BIGINT NOT NULL | FK → `articulo`, `ON DELETE RESTRICT` |
| `cantidad` | NUMERIC(14,4) NOT NULL | `CHECK (cantidad > 0)` |

Índices: `(estado, fecha_comprometida)` en el pedido, y `id_pedido` e `id_articulo` en el detalle (el MPS consultará por estado, fecha y artículo).

La relación `PedidoCliente 1—N PedidoClienteDetalle` usa `cascade = ALL` y `orphanRemoval = true` (mismo patrón que `Bom` / `BomDetalle`). El detalle referencia directamente la entidad `Articulo` del paquete `catalog`, igual que `BomDetalle`.

## 4. Reglas que NO están en el modelo y se implementan en Sp2-02

El modelo solo garantiza lo que puede garantizar la base de datos (cantidad > 0, fecha comprometida ≥ fecha de registro, FKs, estados válidos). Se validarán en el servicio:

- El artículo existe, está **activo** y es de tipo `PRODUCTO_TERMINADO`.
- El pedido tiene al menos una línea.
- No se edita un pedido `CANCELADO`.

## 5. Notas para quien integre (importante)

- **Numeración de migraciones:** `V12` porque `V11__hu42_notificaciones.sql` ya existe (HU-42, Iván). Flyway falla si dos ramas crean la misma versión: antes de integrar en `staging-main`, revisar `backend/src/main/resources/db/migration` y, si otra rama ya integró un V12, usar el siguiente número libre.
- **Perfiles:** `local` usa H2 con `ddl-auto: update` y Flyway desactivado (las tablas se generan desde las entidades); `postgres` usa Flyway y `ddl-auto: validate`, por lo que **la migración y las entidades deben coincidir exactamente** en nombres y tipos de columna.
- **Permisos:** todavía no hay permisos para pedidos. Se decidió reutilizar permisos existentes; se concretarán en Sp2-02 al proteger los endpoints.

## 6. Cómo se verificó

- Las tres entidades compilan contra la entidad `Articulo` real del repositorio.
- La migración se ejecutó en H2 (modo PostgreSQL): una inserción válida resulta `FIRME` por defecto, y una línea con cantidad 0 es rechazada por el `CHECK`.
- Pendiente de ejecutar en cada máquina: `.\scripts\test-all.ps1` y arranque con el perfil `postgres`.
