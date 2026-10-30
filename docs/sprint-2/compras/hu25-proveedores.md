# Sprint 2 · HU-25 Gestión de proveedores

> **Responsable original (PDF):** Martinez.
> **Implementación (Fase 3):** livi. API REST completa sobre el esquema autoritativo
> `proveedor` / `articulo_proveedor` de `V14__sprint2_5_saas.sql` / `docs/base-de-datos/db2.5.txt`.
> En `Martinez` solo existían las entidades JPA (`compras`), sin controller, service ni DTO.

| Tarea Jira | Descripción | Estado |
|---|---|---|
| Sp-71 / HU-25 | Registrar proveedores con datos de contacto y tiempo de entrega | Hecha (`/api/proveedores`) |
| Sp-72 / HU-25 | Asociar artículos a proveedores con precio y *lead time* | Hecha (`/api/proveedores/{id}/articulos`) |
| Sp-73 / HU-25 | Marcar un proveedor predeterminado por artículo | Hecha (único por artículo y empresa) |
| Sp-74 / HU-25 | Desactivar proveedores sin perder historial | Hecha (baja lógica + reactivación) |
| Sp-75 / HU-25 | Catálogo y formulario de proveedores (frontend) | Pendiente |

## 0. Punto de partida

`Martinez` traía `Proveedor` y `ArticuloProveedor` con un multi-tenant incompatible con el canónico
(`@ManyToOne Empresa` + `security/TenantContext` + claim `idEmpresa`). No había endpoints ni
servicios, y la migración `V14__sprint2_proveedores_permisos.sql` de esa rama colisionaba en número
con la de notificaciones de `ev-H`.

Se reimplementó el módulo sobre el modelo canónico:

- `Long empresaId` + `config.tenant.TenantContext` + cabecera `X-Tenant-Id` / claim `empresaId`.
- Las tablas **ya las crea `V14`**; la única migración nueva es `V17` (permisos).
- **No se usa `codigo_proveedor`**: el esquema define `razon_social` como identificador único por
  empresa (`uq_proveedor_empresa_razon`).

## 1. Archivos del módulo (`bo.edu.uagrm.nexomrp.compras`)

| Archivo | Descripción |
|---|---|
| `Proveedor.java` | Entidad de `proveedor` (`id_empresa`, `razon_social`, contacto, teléfono, email, `lead_time_dias`, `activo`). |
| `ArticuloProveedor.java` | Entidad de `articulo_proveedor` (`precio_unitario`, `tiempo_entrega_dias`, `es_predeterminado`). |
| `ProveedorRepository.java` | Búsquedas por empresa y razón social (sin distinguir mayúsculas), más `exists` de unicidad. |
| `ArticuloProveedorRepository.java` | Listado por proveedor/empresa, búsqueda por asociación y predeterminados por artículo. |
| `ProveedorDtos.java` | Records de entrada/salida con validaciones Jakarta. |
| `ProveedorService.java` | Reglas de negocio y aislamiento por tenant. |
| `ProveedorController.java` | Endpoints REST bajo `/api/proveedores`. |
| `db/migration/V17__sprint2_proveedores_permisos.sql` | Siembra los permisos `PROVEEDORES_*` (V14 ya crea las tablas). |
| `src/test/.../compras/ProveedorIntegrationTest.java` | 22 pruebas de integración (H2, perfil `test`). |

## 2. Endpoints

| Método | Ruta | Permiso | Descripción |
|---|---|---|---|
| `GET` | `/api/proveedores?razonSocial=&activo=` | `PROVEEDORES_CONSULTAR` | Lista del tenant, ordenada por razón social. `activo` es opcional: sin él se muestran activos e inactivos. |
| `GET` | `/api/proveedores/{id}` | `PROVEEDORES_CONSULTAR` | Detalle. |
| `POST` | `/api/proveedores` | `PROVEEDORES_CREAR` | Alta (201). |
| `PUT` | `/api/proveedores/{id}` | `PROVEEDORES_EDITAR` | Edición. |
| `DELETE` | `/api/proveedores/{id}` | `PROVEEDORES_DESACTIVAR` | **Baja lógica** (204): `activo = false`. |
| `PUT` | `/api/proveedores/{id}/activar` | `PROVEEDORES_DESACTIVAR` | Reactivación. |
| `GET` | `/api/proveedores/{id}/articulos` | `PROVEEDORES_CONSULTAR` | Artículos suministrados. |
| `POST` | `/api/proveedores/{id}/articulos` | `PROVEEDORES_CREAR` | Asocia artículo (201). |
| `PUT` | `/api/proveedores/{id}/articulos/{idAsociacion}` | `PROVEEDORES_EDITAR` | Edita precio, *lead time* o marca predeterminado. |
| `DELETE` | `/api/proveedores/{id}/articulos/{idAsociacion}` | `PROVEEDORES_EDITAR` | Elimina la asociación (204). |

### Ejemplo de alta
```json
// POST /api/proveedores
{
  "razonSocial": "Aceros del Sur SRL",
  "contacto": "Juan Pérez",
  "telefono": "70000000",
  "email": "contacto@aceros.bo",
  "leadTimeDias": 10
}
```
```json
{
  "id": 1,
  "razonSocial": "Aceros del Sur SRL",
  "contacto": "Juan Pérez",
  "telefono": "70000000",
  "email": "contacto@aceros.bo",
  "leadTimeDias": 10,
  "activo": true
}
```

### Ejemplo de asociación
```json
// POST /api/proveedores/1/articulos
{
  "idArticulo": 2,
  "precioUnitario": 35.5,
  "tiempoEntregaDias": 5,
  "esPredeterminado": true
}
```

## 3. Reglas de negocio

- **Razón social única por empresa**, comparada sin distinguir mayúsculas/minúsculas. El duplicado
  responde `409` con el nombre recibido.
- **Baja lógica**: nunca se borra un proveedor (sus asociaciones e historial se conservan);
  `DELETE` solo cambia `activo`.
- **Artículo válido**: debe existir, ser del mismo tenant y estar activo (`404`/`400`).
- **Una asociación por par proveedor–artículo** (`409` si se repite).
- **Un único proveedor predeterminado por artículo**: al marcar uno se desmarcan los demás del
  mismo tenant y artículo. Al desmarcarlo, el artículo queda sin predeterminado.
- **Valores**: `precioUnitario >= 0` (máx. 4 decimales), `tiempoEntregaDias >= 0`; si no se envía
  `leadTimeDias`, se usa `1`.
- **Texto**: `razonSocial`, `contacto`, `telefono` y `email` se recortan antes de guardar.

## 4. Validaciones y errores

Formato estándar del proyecto (`ApiError`).

| Regla | Dónde | Respuesta |
|---|---|---|
| Razón social obligatoria (máx. 150) | Bean Validation | 400 |
| Email con formato válido (máx. 150) | Bean Validation | 400 |
| `leadTimeDias`, precio y tiempo de entrega no negativos | Bean Validation | 400 |
| Precio con más de 4 decimales | Bean Validation | 400 |
| Artículo inexistente o de otra empresa | Servicio | 404 |
| Artículo inactivo | Servicio | 400 |
| Razón social duplicada | Servicio | 409 |
| Asociación artículo–proveedor duplicada | Servicio | 409 |
| Proveedor/asociación inexistente o de otra empresa | Servicio | 404 |
| Token ausente/inválido / sin permiso | Seguridad | 401 / 403 |

## 5. Notas para quien integre o consuma este módulo

- **No hay `codigo_proveedor`**: la UI debe usar `id` para las rutas y `razonSocial` como etiqueta.
  Si en el futuro se necesita un código corto, será una migración nueva (no editar `V14`).
- **Permisos:** el rol ADMINISTRADOR ya los recibe en `V17`; los roles de compras deben asignarse
  desde la administración de roles. El frontend debe ocultar acciones según
  `PROVEEDORES_CREAR` / `PROVEEDORES_EDITAR` / `PROVEEDORES_DESACTIVAR`.
- **Órdenes de compra (HU-26..33):** cuando existan, deben referenciar `proveedor(id_proveedor)` y
  respetar la baja lógica (no borrar proveedores con órdenes).
- **Multi-tenant:** toda consulta filtra por `id_empresa`; una asociación de otro tenant responde
  `404` (no se revela su existencia).

## 6. Estado de verificación

- **`./mvnw verify` (perfil `test`, H2):** *ProveedorIntegrationTest* **22/22** en verde.
  Cobertura: alta, duplicado `409`, validaciones `400`, listado con filtros, detalle y `404`,
  edición, baja lógica/reactivación, aislamiento por tenant (`X-Tenant-Id`), permisos `403` para
  solo-consulta, asociación de artículos (alta, duplicado, artículo inactivo/ajeno/inexistente),
  edición, borrado y unicidad del predeterminado.
- **Perfil `postgres` (PostgreSQL 16.4):** aplicada `V17` (*now at version v17*),
  `ddl-auto=validate` OK. Comprobación funcional: `GET /api/proveedores` → `200 []`,
  `POST` → `201`, duplicado → `409`, asociación de artículo → `201`, baja lógica → `204`,
  reactivación → `200`.
- **Prueba de punta a punta:** proveedor asociado como predeterminado a la materia prima usada por
  el MRP, sin afectar el cálculo (el MRP aún no consume proveedores; queda para las órdenes de
  compra).
