# Plan: Completar el Backend del Sprint 1 (HU-04 → HU-13)

> Asignado a: agente implementador
> Revisión: agente revisor (read-only, solo pruebas en terminal)
> Fuente de verdad del esquema: `sprin1.sql.txt` (rev.2 corregida)
> Decisiones previas: (1) modelo de seguridad normalizado ya implementado (Fase 1); (2) Flyway reemplaza V1, reset dev; (3) admin en seed, sin BootstrapAdmin; (4) **clasificación ABC = regla 80/15/5**; (5) **solo backend**, no tocar frontend.

## Estado actual (requisito previo)

Fase 1 completada y verificada:

- Migraciones `V1__seguridad.sql` (usuario, rol, permiso, usuario_rol, rol_permiso) y `V2__seguridad_seeds.sql` (5 roles, 23 permisos, admin `admin@nexo.local` / `Admin123!`).
- Paquete `security`: `Usuario`, `Rol`, `Permiso`, repos con `JOIN FETCH`, `UsuarioService`/`Controller` (`/api/users`), auth JWT con claims `roles` + `permisos` (`PERMISO_<MODULO>_<ACCION>`), `SecurityConfig` con convertidor combinado.
- Suite verde: `.\mvnw.cmd -B -ntp test` → 6 tests OK.

## Objetivo del entregable

Completar el backend del Sprint 1 (HU-04 a HU-13) según `sprin1.sql.txt`, compartimentado en fases con entrega y validación incremental. No se implementa frontend.

---

## 0. Entregables previos (hacer primero)

1. **Cerrar pendiente de la Fase 1**: validar `V1`/`V2` contra PostgreSQL real con `ddl-auto: validate`. Si Docker responde:
   `docker compose up -d postgres` + `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=postgres`. Si no responde, registrar el pendiente y continuar.
2. **Actualizar `docs/api/api-sprint1.md`**: documentar `DELETE /api/users/{id}` y el mapeo nuevo (nombre/apellido/roles/activo/rolIds).
3. **Crear migraciones V3–V5** (definen todo el esquema MRP restante de una vez):

### `backend/src/main/resources/db/migration/V3__sprint1_mrp_schema.sql`

Copiar el SQL faltante de `sprin1.sql.txt` (idéntico, sin alterar):

- `parametro_sistema` (horizonte_semanas, unidad_tiempo_defecto, moneda, creado_en, actualizado_en)
- `calendario_fabrica` (fecha UNIQUE, es_laborable, motivo_no_laborable)
- `unidad_medida` (nombre UNIQUE, simbolo UNIQUE)
- `articulo` (codigo UNIQUE, descripcion, tipo CHECK, **origen CHECK COMPRADO/FABRICADO/FANTASMA**, lead_time, clasificacion_abc CHECK A/B/C, low_level_code, activo, creado_en, FK unidad)
- `parametro_planificacion` (id_articulo UNIQUE FK CASCADE, stock_seguridad, punto_reorden, lote_minimo, lote_multiplo, politica_lote CHECK LOTE_A_LOTE/CANTIDAD_FIJA/POQ)
- `bom` (id_articulo FK RESTRICT, fecha, estado CHECK ACTIVO/INACTIVO/BORRADOR)
- `bom_detalle` (cantidad > 0, merma 0..<100, UNIQUE id_bom+componente, FKs)
- `almacen` (nombre UNIQUE, activo)
- `ubicacion` (UNIQUE almacen+nombre, FK CASCADE)
- `stock` (cantidad_disponible >= 0, cantidad_reservada >= 0, UNIQUE articulo+almacen, FKs RESTRICT)
- `movimiento_inventario` (tipo CHECK ENTRADA/SALIDA/AJUSTE_POSITIVO/AJUSTE_NEGATIVO, cantidad > 0, fecha, motivo NOT NULL, FKs articulo/almacen/usuario/ubicacion nullable)
- Los 7 índices: idx_articulo_codigo, idx_articulo_tipo, idx_articulo_low_level, idx_bom_articulo, idx_bom_detalle_bom, idx_bom_detalle_comp, idx_mov_articulo_fecha, idx_mov_ubicacion.

### `backend/src/main/resources/db/migration/V4__sprint1_mrp_seeds.sql`

Copiar seeds de `sprin1.sql.txt`:

- `parametro_sistema` (12, 'SEMANA', 'BOB')
- `unidad_medida`: Unidad/und, Kilogramo/kg, Metro/m, Litro/L
- `almacen`: 'Almacén Central Planta'

### `backend/src/main/resources/db/migration/V5__sprint1_stock_trigger.sql`

PostgreSQL exclusivo:

- `fn_aplicar_movimiento()`: ENTRADA/AJUSTE_POSITIVO → upsert `stock` (+cantidad); SALIDA/AJUSTE_NEGATIVO → `UPDATE ... AND cantidad_disponible - cantidad >= 0`, `IF NOT FOUND RAISE EXCEPTION`.
- `trg_movimiento_stock` AFTER INSERT ON `movimiento_inventario`.

> Nota: las migraciones solo las ejecuta Flyway en el perfil `postgres`. `local`/`test` (H2) generan el esquema con Hibernate; por eso el servicio debe replicar el invariante del trigger.

---

## Plantilla común por fase

Cada fase debe entregar, dentro del paquete de su dominio:

- Entidades JPA mapeadas **exactas** al DDL (valida `ddl-auto: validate`): nombres de tabla/columna snake_case, tipos (`BIGINT identity` → `GenerationType.IDENTITY`; `NUMERIC(14,4)` → `BigDecimal`; `NUMERIC(5,2)` → `BigDecimal`; fechas → `LocalDate`/`LocalDateTime`; `TIMESTAMPTZ` → `Instant`; enums con `@Enumerated(EnumType.STRING)`).
- Repositorios (con `JOIN FETCH` donde evite N+1/lazy).
- Servicio con reglas de negocio y `@Transactional`.
- DTOs como records inmutables en una clase `XxxDtos` por módulo.
- Controlador REST con `@PreAuthorize("hasAuthority('PERMISO_<MODULO>_<ACCION>')")` (nunca solo `hasRole` para los módulos nuevos; admin ya tiene todos los permisos).
- Tests de integración en `src/test/java/...` con `@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")`, patrón de `AuthFlowIntegrationTest`.
- Convenciones: errores en español vía `ConflictException`/`NotFoundException`; sin comentarios nuevos; 4 espacios; sin commits.

---

## Fase 2 · HU-04 Parámetros del sistema — paquete `settings`

Tareas del sprint: Sp-15, Sp-16, Sp-17, Sp-18 (parte backend).

### Entidades

- `ParametroSistema` → `parametro_sistema` (id long, horizonteSemanas int, unidadTiempoDefecto String, moneda String, creadoEn/actualizadoEn Instant).
- `CalendarioFabrica` → `calendario_fabrica` (id, fecha LocalDate unique, esLaborable boolean, motivoNoLaborable String).
- `UnidadMedida` → `unidad_medida` (id, nombre unique, simbolo unique).

### Endpoints

- `GET /api/configuracion` · `PERMISO_PARAMETROS_SISTEMA_CONSULTAR`
- `PUT /api/configuracion` · `PERMISO_PARAMETROS_SISTEMA_EDITAR`
- `GET /api/configuracion/calendario` (filtro por rango de fechas opcional) · CONSULTAR
- `POST /api/configuracion/calendario` · CREAR
- `PUT /api/configuracion/calendario/{id}` · EDITAR
- `DELETE /api/configuracion/calendario/{id}` · EDITAR (borrado de feriado equivocado; o `DESACTIVAR` si se prefiere, pero PARAMETROS_SISTEMA no tiene DESACTIVAR en el seed → usar EDITAR)
- `GET /api/unidades-medida` · `PERMISO_ARTICULOS_CONSULTAR` (las unidades son insumo del catálogo)
- `POST/PUT /api/unidades-medida` · `PERMISO_ARTICULOS_CREAR`/`EDITAR`

### Reglas

- `PUT /api/configuracion` valida horizonte `> 0`; `unidad_tiempo_defecto` y `moneda` no vacíos.
- Un calendario sin configuración = `parametro_sistema` con semilla de V4 (siempre un solo registro; asegurar/seleccionar el primero).

### Pruebas

- Carga de parámetros por defecto y modificación (GET/PUT).
- CRUD calendario: alta de día no laborable, edición de motivo, borrado.
- CRUD unidades y rechazo de duplicados (nombre/símbolo).

---

## Fase 3 · HU-05/06 Registro de artículos y clasificación ABC — paquete `catalog`

Tareas del sprint: Sp-19, Sp-20, Sp-22, Sp-23, Sp-24, Sp-26 (parte backend).

### Entidades

- `Articulo` → `articulo`
  - Enums (columnas de texto): `TipoArticulo` (PRODUCTO_TERMINADO, SUBENSAMBLE, COMPONENTE, MATERIA_PRIMA); `Origen` (COMPRADO, FABRICADO, FANTASMA); `ClaseAbc` (A, B, C).
  - Campos: codigo unique, descripcion, unidadMedida (FK), leadTime int, clasificacionAbc, lowLevelCode int (mantener, se recalcula en Fase 5), activo, creadoEn.

### Endpoints

- `GET /api/articulos` (búsqueda por código/descripción + filtro `tipo`, `clase`) · `PERMISO_ARTICULOS_CONSULTAR`
- `GET /api/articulos/{id}` · CONSULTAR
- `POST /api/articulos` (código único → `ConflictException`) · `PERMISO_ARTICULOS_CREAR`
- `PUT /api/articulos/{id}` (sin código duplicado) · `PERMISO_ARTICULOS_EDITAR`
- `DELETE /api/articulos/{id}` (desactivación lógica `activo=false`, 204) · `PERMISO_ARTICULOS_DESACTIVAR`
- `POST /api/articulos/calcular-abc` · `PERMISO_ARTICULOS_EDITAR` → recalcula clase de todos
- `PUT /api/articulos/{id}/clase-abc` (`{"clase":"A|B|C"}`) corrección manual · `PERMISO_ARTICULOS_EDITAR`
- `GET /api/unidades-medida` usable por el listado (ver Fase 2).

### Regla ABC (decisión): 80/15/5

1. Entrada: demanda/consumo por artículo. Fuente mínima para Sprint 1: un valor de consumo anual por artículo. Si no hay datos de demanda aún, definir `parametro_sistema`/endpoint para cargar un `consumo_anual` por artículo (decidir e implementar una forma simple, ej. columna o tabla auxiliar `articulo.consumo_anual` — SI se agrega una columna nueva, hacerlo en migración V3 con su CHECK `>= 0` y DEFAULT 0, y en la entidad).
2. Ordenar desc por valor de consumo; acumular % del total.
3. A = primer 80% acumulado, B = siguiente 15%, C = último 5%.
4. Permitir corrección manual posterior (no se pisa al recalcular si se marcó manual — añadir flag `abc_manual` en `articulo` si se requiere).
5. Recalcular solo para artículos sin `abc_manual` (si el flag existe).

### Pruebas

- CRUD artículos con código único y filtros por tipo.
- Cálculo ABC 80/15/5 sobre conjunto de prueba (verificar asignación A/B/C).
- Corrección manual y persistencia tras recálculo.

---

## Fase 4 · HU-13 Parámetros de planificación por artículo — paquete `catalog`

Tareas del sprint: Sp-49, Sp-50, Sp-52 (parte backend).

### Entidad

- `ParametroPlanificacion` → `parametro_planificacion` (id, articulo 1-1 unique, stockSeguridad BigDecimal, puntoReorden BigDecimal, loteMinimo BigDecimal > 0, loteMultiplo BigDecimal > 0, politicaLote enum LOTE_A_LOTE/CANTIDAD_FIJA/POQ).

### Endpoints

- `GET /api/articulos/{id}/parametros-planificacion` · `PERMISO_ARTICULOS_CONSULTAR` (o `PERMISO_INVENTARIO_CONSULTAR` — elegir uno y usar el mismo en toda la HU; sugerido ARTICULOS)
- `PUT /api/articulos/{id}/parametros-planificacion` (crea si no existe, valida >0 y política) · `PERMISO_ARTICULOS_EDITAR`

### Pruebas

- Configuración sobre el catálogo de prueba; validaciones (loteMinimo/multiplo > 0, stockSeguridad >= 0).

---

## Fase 5 · HU-07/08 Listas de materiales (BOM) — paquete `bom`

Tareas del sprint: Sp-27, Sp-28, Sp-29, Sp-31, Sp-32, Sp-33 (parte backend).

### Entidades

- `Bom` → `bom` (id, articulo, fecha, estado enum ACTIVO/INACTIVO/BORRADOR).
- `BomDetalle` → `bom_detalle` (id, bom, articuloComponente, cantidad BigDecimal > 0, merma BigDecimal 0..<100).

### Reglas de negocio

- **Validación de referencias circulares (Sp-28)**: al crear/editar un `bom_detalle`, verificar que el artículo padre no aparezca como descendiente del componente (recorrido recursivo sobre BOMs). Si hay ciclo → `ConflictException`.
- **Cálculo automático de low_level_code (Sp-29)**: recorrido BFS/ordenación topológica desde los PRODUCTO_TERMINADO (low level 0); asignar el nivel máximo a cada artículo al aparecer como componente. Recalcular al guardar BOM o artículo (método `recalcularLowLevelCodes()` en servicio).
- **Explosión (Sp-32)**: `GET /api/articulos/{id}/explosion` devuelve el árbol multinivel con `cantidad_requerida` acumulada incluyendo merma (`cantidad_por_unidad * (1 + merma/100)`), nivel por nivel. Aplicar opcional `low_level_code` como orden.
- **Implosión (Sp-33)**: `GET /api/articulos/{id}/implosion` devuelve en qué BOMs/productos se usa el componente (recorrido inverso).
- Un BOM por artículo en estado ACTIVO (evitar ambigüedad): validar al cambiar estado; alternativa: permitir BORRADOR múltiple y un solo ACTIVO.

### Endpoints

- `GET /api/boms` (opcional filtro por artículo) y `GET /api/boms/{id}` · `PERMISO_BOM_CONSULTAR`
- `POST /api/boms` · `PERMISO_BOM_CREAR`
- `PUT /api/boms/{id}` (estado, fecha, detalles completos) · `PERMISO_BOM_EDITAR`
- `DELETE /api/boms/{id}` · `PERMISO_BOM_DESACTIVAR` (desactiva → estado INACTIVO) o borrado real de BORRADOR
- `GET /api/boms/{id}/arbol` → árbol del BOM · CONSULTAR
- `GET /api/articulos/{id}/explosion` · CONSULTAR
- `GET /api/articulos/{id}/implosion` · CONSULTAR

### Pruebas

- Carga de un producto de 3 niveles con mermas; verificación de la explosión.
- Rechazo de referencia circular.
- `low_level_code` correcto tras recálculo.
- Implosión correcta ("dónde se usa").

---

## Fase 6 · HU-10/11/12 Almacenes, movimientos, saldos y kardex — paquete `inventory`

Tareas del sprint: Sp-36, Sp-37, Sp-39, Sp-40, Sp-41, Sp-42, Sp-44, Sp-45, Sp-46, Sp-48 (parte backend).

### Entidades

- `Almacen` → `almacen` (id, nombre unique, activo).
- `Ubicacion` → `ubicacion` (id, almacen FK, nombre, unique por almacén).
- `Stock` → `stock` (id, articulo FK, almacen FK, cantidadDisponible BigDecimal, cantidadReservada BigDecimal, unique articulo+almacen). **Sin FK a ubicación** (así está en `sprin1.sql.txt`).
- `MovimientoInventario` → `movimiento_inventario` (id, articulo, almacen, usuario, ubicacion nullable, tipo enum ENTRADA/SALIDA/AJUSTE_POSITIVO/AJUSTE_NEGATIVO, cantidad > 0, fecha, motivo not null).

### Reglas de negocio

- **Registro transaccional (Sp-41)**: en un `@Transactional`, insertar el movimiento y actualizar `Stock`:
  - ENTRADA/AJUSTE_POSITIVO → crear stock si no existe o `+cantidad`.
  - SALIDA/AJUSTE_NEGATIVO → `-cantidad` solo si `cantidadDisponible >= cantidad`; si no → `ConflictException`/400 con mensaje "Stock insuficiente..." (replica del trigger `V5`, qué también actúa en PostgreSQL).
  - Método **atómico** de actualización: usar `UPDATE ... WHERE id_articulo=? AND id_almacen=? AND cantidad_disponible >= ?` y verificar filas afectadas (evita carreras).
- **Saldos (Sp-45)**: `GET /api/saldos` (filtros artículo/almacén opcionales) → disponibilidad actual desde `stock`, incluye `cantidad_reservada`.
- **Kardex (Sp-46)**: `GET /api/movimientos` con filtros `articulo`, `almacen`, `desde`, `hasta` (fecha); devuelve historial ordenado por fecha y saldo resultante.
- Seguridad: `id_usuario` del movimiento proviene del token (autenticado), no del body.
- Prueba de consistencia (Sp-48): saldo = suma de `cantidad` ponderada por signo según tipo; test que lo comprueba.

### Endpoints

- `GET /api/almacenes` · `PERMISO_ALMACENES_CONSULTAR`
- `POST/PUT /api/almacenes` y `DELETE /api/almacenes/{id}` (activo=false) · CREAR/EDITAR/DESACTIVAR
- `GET/POST/PUT/DELETE /api/almacenes/{id}/ubicaciones` · `PERMISO_ALMACENES_*`
- `POST /api/movimientos` · `PERMISO_INVENTARIO_CREAR`
- `GET /api/movimientos` (kardex) · `PERMISO_INVENTARIO_CONSULTAR`
- `GET /api/saldos` · `PERMISO_INVENTARIO_CONSULTAR`

### Pruebas

- ENTRADA crea stock y sube saldo; SALIDA lo baja y **rechaza cuando no alcanza**; AJUSTE ±.
- Kardex con rango de fechas.
- Consistencia saldo vs movimientos (Sp-48).
- Auditoría: `id_usuario` guardado desde el token.

---

## Fase 7 · Integración (Sp-53)

- Verificar **toda** la suite: `.\mvnw.cmd -B -ntp test` en verde.
- Cumplimiento de `docs/arquitectura/arquitectura.md`: ningún módulo accede directamente a repositorios/tablas de otro módulo (grep de referencias cruzadas — el revisor la ejecuta).
- Validación real con PostgreSQL/Flyway: `docker compose up -d postgres` + perfil `postgres` (`ddl-auto: validate`) aplicando V1→V5 y smoke test de login.
- Actualizar `docs/api/api-sprint1.md` con todos los endpoints nuevos y sus permisos.
- Dejar el incremento listo (sin commit salvo instrucción explícita).

---

## Criterios de aceptación globales

- Flyway aplica V1→V5 sin errores en PostgreSQL; `ddl-auto: validate` pasa.
- Todos los endpoints del Sprint 1 funcionan y responden 401 sin token y 403 sin el permiso del módulo.
- Saldos nunca negativos (doble protección trigger + servicio).
- Referencias circulares rechazadas; explosión/implosión correctas; ABC 80/15/5 correcto.
- Suite `mvnw test` 100% verde.

## Verificación del revisor

1. `.\mvnw.cmd -B -ntp test` (backend).
2. Grep de acceso cruzado entre módulos y de cualquier referencia a `security` desde `settings/catalog/bom/inventory` fuera de lo público.
3. (Opcional) arranque con perfil `postgres` y Flyway V1→V5.
4. Generar un documento en docs de toda la documentacion de los endpoints del sprint 1, con contexto.
