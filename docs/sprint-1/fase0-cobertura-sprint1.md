# Fase 0 — Auditoría de Cobertura del Backend Sprint 1

> **Fecha:** 2026-09-17 · **Modo:** solo lectura (no se modificó código).
> **Alcance:** verificar que el backend del Sprint 1 implementa todas las tareas de backend del cronograma (Sp-01..53) y registrar bugs/discrepancias encontradas para el plan de pulido.
> **Fuentes:** `proyecto_si2_grupo8.docx (1).pdf` (cronograma), `docs/api/api-sprint1.md` (doc canónica), código en `backend/src/main/java`, migraciones `V1..V5`, suite de tests (17 tests).

---

## 1. Checklist de cobertura Sp-01..53

Leyenda: `OK` = implementado y probado; `IMPL` = implementado pero sin test; `GAP` = falta algo; `FRONTEND` = tarea Angular (fuera del backend); `TEST` = tarea de pruebas.

| Id | Tarea del cronograma | Tipo | Estado | Evidencia (endpoint / test) |
|---|---|---|---|---|
| Sp-01 | Proyecto base Spring Boot + PostgreSQL | Backend | OK | `backend/pom.xml`, `application-postgres.yml` |
| Sp-02 | Docker Compose y repositorio | Infra | OK* | `compose.yaml` (*uso real pendiente: Docker no disponible en esta máquina) |
| Sp-03 | Entidad Usuario + cifrado BCrypt | Backend | OK | `security/Usuario.java`, `SecurityConfig.java:55-57` (BCrypt 12) |
| Sp-04 | Endpoint autenticación con JWT | Backend | OK | `POST /api/auth/login` → `AuthFlowIntegrationTest.loginReturnsJwtAndCurrentUser` |
| Sp-05..07 | Validación de token JWT | Backend | OK | `JwtTokenService`, `SecurityConfig` |
| Sp-08..11 | Login Angular + guard de rutas | FRONTEND | FRONTEND | — |
| Sp-12 | Probar flujo login / expiración | TEST | **GAP parcial** | Login OK/401 sin token probado; **expiraciones/token vencido sin test** |
| Sp-13 | Probar cierre de sesión | FRONTEND | FRONTEND | Backend stateless (sin endpoint logout; correcto) |
| Sp-13b | CRUD usuarios backend (crear/editar/desactivar) | Backend | **GAP test** | Endpoints `POST/PUT/DELETE /api/users` existen (`UsuarioController`), **solo `GET` está probado** |
| Sp-13c | Validaciones correo único y campos obligatorios | Backend | **GAP test** | Implementado (`UsuarioService.java:55` `existsByEmailIgnoreCase`); sin test de 409 |
| Sp-13d | Listado/formulario de usuarios Angular | FRONTEND | FRONTEND | — |
| Sp-13e | Probar alta/edición/desactivación de usuarios | TEST | **GAP** | Sin test de CRUD de usuarios |
| Sp-13f | Modelar Rol y Permiso | Backend | OK | `security/Rol.java`, `security/Permiso.java`, `V1__seguridad.sql` |
| Sp-13g | Asignación de roles a usuarios | Backend | OK (sin test directo) | `UsuarioService.assignRolesByIds` (cubierto por Sp-14) |
| Sp-13h | Spring Security restringe endpoint por rol | Backend | OK | `SecurityConfig` + `@PreAuthorize`; `testSecurityPermissionsBoundary` |
| Sp-13i | Pantalla asignación de roles Angular | FRONTEND | FRONTEND | — |
| Sp-14 | Probar acceso con los 5 roles | TEST | OK | `testSP14RolesAlmaceneroYJefeProduccion` + `testSecurityPermissionsBoundary` |
| Sp-15 | Modelar parámetros generales | Backend | OK | `settings/*`, `testHU04SettingsAndCalendarFlow` |
| Sp-16 | Calendario de fábrica (hábiles/feriados) | Backend | OK | `CalendarioFabrica`, `testHU04` |
| Sp-17 | Endpoint y pantalla de configuración | Backend | OK | `GET/PUT /api/configuracion`, `testHU04` |
| Sp-18 | Probar carga de parámetros por defecto | TEST | OK | `testHU04` |
| Sp-19 | Modelar Artículo (tipo, unidad, lead time) | Backend | OK | `catalog/Articulo.java` |
| Sp-20 | CRUD artículos + código único | Backend | OK | `CatalogController`, `testHU05AndHU06`, `testSP22FiltrosDeArticulos` |
| Sp-21 | Listado de artículos con búsqueda/filtros Angular | FRONTEND | FRONTEND | — |
| Sp-22 | Cargar catálogo de prueba y verificar CRUD | TEST | OK | `testSP22FiltrosDeArticulos` |
| Sp-23 | Cálculo ABC por valor de consumo | Backend | OK | `POST /api/articulos/calcular-abc`, `testHU05` (línea 268) |
| Sp-24 | Corrección manual de clase ABC | Backend | OK | `PUT /api/articulos/{id}/clase-abc`, `testHU05` (líneas 289-295, `abcManual=true`) |
| Sp-25 | Mostrar clase ABC en listado/ficha Angular | FRONTEND | FRONTEND | — |
| Sp-26 | Probar ABC sobre conjunto de prueba | TEST | OK | `testHU05` |
| Sp-27 | Modelar lista de materiales (cantidad/merma) | Backend | OK | `bom/*`, `V3` |
| Sp-28 | Validación de referencias circulares | Backend | OK | `BomService.validarReferenciaCircular`, `testHU07` (353-365) |
| Sp-29 | Cálculo automático low-level code | Backend | OK | `BomService.recalcularLowLevelCodes`, `testHU07` (347-351) |
| Sp-30 | Editor de árbol de BOM Angular | FRONTEND | FRONTEND | — |
| Sp-31 | Probar producto de 3 niveles con mermas | TEST | OK | `testHU07` (BIC/RUE/LLA+RAD) |
| Sp-32 | Servicio de explosión nivel por nivel | Backend | OK | `GET /api/articulos/{id}/explosion`, `testHU07` |
| Sp-33 | Consulta de implosión (dónde se usa) | Backend | **GAP test** | `GET /api/articulos/{id}/implosion` implementado, **sin test** |
| Sp-34 | Vistas de explosión/implosión Angular | FRONTEND | FRONTEND | — |
| Sp-35 | Probar consultas sobre varios niveles | TEST | **GAP parcial** | Solo explosión cubierta; implosión sin probar |
| Sp-36 | Modelar Almacén y Ubicación | Backend | OK | `inventory/Almacen.java`, `Ubicacion.java` |
| Sp-37 | CRUD almacenes y ubicaciones | Backend | OK | `InventoryController`, `testSP39AlmacenesUbicacionesCRUD` |
| Sp-38 | Pantalla administración de almacenes Angular | FRONTEND | FRONTEND | — |
| Sp-39 | Probar alta/edición/desactivación de almacén | TEST | OK | `testSP39` |
| Sp-40 | Modelar Movimiento (tipos) | Backend | OK | `MovimientoInventario`, `TipoMovimiento` |
| Sp-41 | Registro transaccional con actualización de saldo | Backend | OK | `POS /api/movimientos`, `testHU10AndHU11` |
| Sp-42 | Validación de saldos negativos no autorizados | Backend | OK | 409 "Stock insuficiente", `testHU10` |
| Sp-43 | Formulario de movimientos Angular | FRONTEND | FRONTEND | — |
| Sp-44 | Probar 3 tipos de movimiento y reversión de error | TEST | OK | `testSP44AjustesDeInventario` |
| Sp-45 | Saldo disponible por artículo y almacén | Backend | OK | `GET /api/saldos`, `testHU10` (421) y `testSP39` (483) |
| Sp-46 | Kardex con filtro por rango de fechas | Backend | OK* | `GET /api/movimientos`, `testSP46KardexFiltradoPorRangoDeFechas` (*fix de saldo absoluto pendiente, ver hallazgo K1) |
| Sp-47 | Vista de saldos y detalle kardex Angular | FRONTEND | FRONTEND | — |
| Sp-48 | Consistencia saldo vs movimientos | TEST | OK | `testHU10` (aserciones 100→60→25→130→110) |
| Sp-49 | Extender artículo con stock seguridad/punto reorden/lote | Backend | OK | `parametro_planificacion`, `testSP52ParametrosPlanificacion` |
| Sp-50 | Política de dimensionamiento de lote | Backend | OK | `PoliticaLote`, `testSP52` |
| Sp-51..52 | Pantalla de parámetros de planificación Angular | FRONTEND | FRONTEND | — |
| Sp-53 | Pruebas de integración y despliegue | TEST | **PARCIAL** | Suite 17 tests verde; **despliegue/Docker pendiente** y gaps de tests (G1-G5) |

### Resumen
- Backend implementado: **100 % de las tareas de backend del Sprint 1** (nada de backend falta; *GET /api/boms/{id}/arbol* del plan de fase 5 se omitió deliberadamente y no está en la doc canónica).
- Cobertura de pruebas: **17 tests** (11 flujo de negocio + 5 auth + 1 context load). Huecos reales: CRUD usuarios, implosión, token vencido, usuario desactivado.

---

## 2. Mapa endpoints → tests

| Endpoint | Permiso | Test |
|---|---|---|
| `POST /api/auth/login` | público | AuthFlow (OK / inválido) |
| `GET /api/auth/me` | autenticado | — (sin test explícito, cubierto por login) |
| `GET /api/system/info`, `GET /actuator/health` | público | — |
| `GET /api/users` | ADMINISTRADOR | AuthFlow (sin token 401, admin 200, no-admin 403) |
| `POST/PUT/DELETE /api/users{/id}` | ADMINISTRADOR | **SIN TEST** |
| `GET/PUT /api/configuracion` | PARAMETROS_SISTEMA_{C,E} | testHU04 |
| `GET/POST/PUT/DELETE /api/configuracion/calendario{/id}` | PARAMETROS_SISTEMA_{C,C,E,E} | testHU04 |
| `GET/POST/PUT /api/unidades-medida{/id}` | ARTICULOS_{C,C,E} | testHU04 (CRUD + duplicado) |
| `GET/POST /api/articulos`, `PUT/DELETE /api/articulos/{id}` | ARTICULOS_{C,C,E,D} | testHU05, testSP22 |
| `POST /api/articulos/calcular-abc` | ARTICULOS_E | testHU05 |
| `PUT /api/articulos/{id}/clase-abc` | ARTICULOS_E | testHU05 |
| `GET/PUT /api/articulos/{id}/parametros-planificacion` | ARTICULOS_{C,E} | testSP52 |
| `GET/POST /api/boms`, `GET/PUT/DELETE /api/boms/{id}` | BOM_{C,C,E,D} | testHU07 |
| `GET /api/articulos/{id}/explosion` | BOM_C | testHU07 |
| `GET /api/articulos/{id}/implosion` | BOM_C | **SIN TEST** |
| `GET/POST/PUT/DELETE /api/almacenes{/id}` | ALMACENES_{C,C,E,D} | testSP39 |
| `GET/POST/PUT/DELETE /api/almacenes/{id}/ubicaciones{/id}` | ALMACENES_{C,C,E,D} | testSP39 |
| `GET /api/saldos` | INVENTARIO_C | testHU10, testSP39 |
| `POST /api/movimientos` | INVENTARIO_CREAR | testHU10, testSP44 |
| `GET /api/movimientos` (kardex) | INVENTARIO_C | testHU10, testSP46 |

---

## 3. Matriz de permisos real (resumen)

- Los 17 permisos usados por `@PreAuthorize` existen en `V2__seguridad_seeds.sql`. **Sin huecos** (no existe permiso referenciado sin semilla).
- Permisos del seed **sin uso**: `SEGURIDAD_{CREAR,EDITAR,DESACTIVAR,CONSULTAR}` e `INVENTARIO_{EDITAR,DESACTIVAR}` (6/23).
- **Sobre-permisos (hallazgo P1):** `V2__seguridad_seeds.sql:30-32` otorga `INVENTARIO_CREAR` a `PLANIFICADOR` y `COMPRADOR` (pueden hacer SALIDA/AJUSTE_NEGATIVO) y `ALMACENES_CREAR/EDITAR/DESACTIVAR` a `ALMACENERO`.
- Decisión tomada (least-privilege): revocar `INVENTARIO_CREAR` de `COMPRADOR` y `PLANIFICADOR` (dejan `INVENTARIO_CONSULTAR`); alinear seed + tests + doc.

---

## 4. Hallazgos consolidados (para el plan de pulido)

### Correctitud de negocio
| # | Severidad | Hallazgo | Archivo:línea |
|---|---|---|---|
| K1 | CRÍTICA | Kardex acumula el saldo desde 0 dentro de la ventana `desde..hasta` (ignora movimientos previos) → saldoResultante incorrecto en primera fila | `InventoryService.java:261`, `MovimientoInventarioRepository.java:20-21` |
| A1 | IMPORTANTE | ABC 80/15/5 calculado con el acumulado *previo* al ítem (clasifica mal) | `CatalogService.java:137-148` |
| A2 | IMPORTANTE | `GET /parametros-planificacion` y `GET /configuracion` persisten por defecto dentro de `@Transactional(readOnly=true)` | `CatalogService.java:155-164`, `SettingsService.java:30-33` |
| A3 | IMPORTANTE | `updateBom` hace `clear()` + re-insert → riesgo 500 por UNIQUE, regen de IDs | `BomService.java:123-131` |
| A4 | IMPORTANTE | BOM: no valida componentes duplicados (500 en vez de 409), ni activos/inexistentes, ni BOM vacío; `createBom` doble save | `BomService.java:61-97` |
| A5 | MENOR | `PUT /api/articulos/{id}` y `PUT /api/boms/{id}` pueden cambiar estado con permiso EDITAR saltando DESACTIVAR | `CatalogService.java:72-99`, `BomService.java:99-137` |
| A6 | MENOR | Semántica de merma pendiente de decisión (plan: `/(1-m/100)`) | `BomService.java:166` |
| A7 | MENOR | `desde > hasta` no validado (kardex y calendario) → lista vacía silenciosa | `InventoryController.java:114-115`, `SettingsController.java:50-51` |
| A8 | MENOR | Calendario permite `esLaborable=true` con `motivoNoLaborable` y `esLaborable=false` sin motivo | `SettingsDtos.java:58-69` |
| A9 | MENOR | Movimientos permitidos contra almacén desactivado; `disableAlmacen` no verifica stock/movimientos; `listSaldos` no filtra activo | `InventoryService.java:98-103,173-174` |
| A10 | MENOR | Parámetros planificación sin validar relaciones (loteMultiplo≥loteMinimo, puntoReorden≥stockSeguridad) | `CatalogService.java:166-179` |

### Seguridad
| # | Severidad | Hallazgo | Archivo:línea |
|---|---|---|---|
| S1 | CRÍTICA | **H2-console `permitAll`** con CSRF off y perfil por defecto `local` → consola de BD accesible sin auth | `SecurityConfig.java:44`, `application.yml:5`, `application-local.yml:6-9` |
| S2 | CRÍTICA | **JWT secret hardcodeado por defecto** (`nexomrp-desarrollo-secreto-cambiar-antes-de-produccion`); cualquiera con el código puede forjar tokens (HS256) | `application.yml:36`, `compose.yaml:28` |
| S3 | IMPORTANTE | Login de usuario inactivo lanza `DisabledException` **sin handler** → 500/no-JSON (esperado 401 estándar) | `CustomUserDetailsService.java:47`, `ApiExceptionHandler.java:28-31` |
| S4 | IMPORTANTE | Token no se revoca al desactivar usuario (TTL 8 h); `registrarMovimiento` valida existencia, no `activo` | `SecurityConfig.java:86-103`, `InventoryService.java:176-177`, `JwtTokenService.java:32` |
| S5 | IMPORTANTE | ADMIN puede desactivarse a sí mismo / quitarse el rol → lockout total sin guarda | `UsuarioService.java:77-92` |
| S6 | MENOR | JWT sin `iss`/`jti`; claims roles planos | `JwtTokenService.java:49-57` |
| S7 | MENOR | Credenciales de BD con defaults en repo (solo para dev) | `application.postgres.yml:5`, `compose.yaml:9` |
| S8 | MENOR | Perfil por defecto `local` desactiva Flyway → `mvn spring-boot:run` no aplica seeds/trigger reales | `application.yml:5`, `application-local.yml:10-14` |

### Robusteza / código
| # | Severidad | Hallazgo | Archivo:línea |
|---|---|---|---|
| R1 | IMPORTANTE | Sin handlers de `DataIntegrityViolationException`, `PSQLException`, `MethodArgumentTypeMismatchException`, `DisabledException` → 500 en vez de 409/400/401 | `ApiExceptionHandler.java:18-33` |
| R2 | MENOR | N+1 y algoritmo frágil de `recalcularLowLevelCodes` (variable muerta, cola duplicada, techo `n*5`) y N+1 en `listBoms` | `BomService.java:43-51,236-298` |
| R3 | MENOR | Métodos muertos en repositorios | varios repos |
| R4 | MENOR | Paridad H2/prod: unicidades de V3 no declaradas en entidades | `Stock`, `Ubicacion` |
| R5 | MENOR | Detección de trigger solo por nombre de motor (doble invariante Java/SQL) | `InventoryService`, `V5` |

### Discrepancias doc vs código (`docs/api/api-sprint1.md`)
| # | Doc | Código | Estado |
|---|---|---|---|
| D1 | "Todos los endpoints excepto login/health asegurados" (línea 12) | `/api/system/info` público y `/h2-console/**` público | Actualizar doc tras fix S1 |
| D2 | Claim `roles` como `ROLE_X` dentro del token (línea 16) | El claim guarda nombre plano (`ADMINISTRADOR`); prefijo se agrega al construir autoridades | Actualizar doc |
| D3 | Kardex "saldo acumulado paso a paso" (líneas 335-338) | Implementación relativa a ventana (K1) | Fix K1 + doc (segmento obligatorio, apertura) |
| D4 | Endpoints documentados no implementados | Ninguno (todos existen) | OK |
| D5 | Endpoints de código sin documentar | `/h2-console/**` (se eliminará/restringirá) | con fix S1 |

---

## 5. Gaps de prueba (backlog del plan de pulido)

| # | Gap | Impacto |
|---|---|---|
| G1 | **CRUD de usuarios sin test** (POST/PUT/DELETE `/api/users`, correo duplicado 409, campos requeridos 400, desactivación 204) | Funcionalidad probada (Sp-13b/13c/13e) |
| G2 | **Implosión sin test** (Sp-33/35) | Funcionalidad probada |
| G3 | **Login con usuario desactivado** → 401 (hoy 500, hallazgo S3) | Bug real |
| G4 | **Token vencido** → 401 (Sp-12) | Flujo de expiración sin probar |
| G5 | Test de 401 sin token para endpoints privados en masa (solo login/users probados) | Cobertura de seguridad parcial |

## 6. Adiciones al plan de pulido (derivan de esta Fase 0)

1. **Seguridad (nuevos):** restringir/eliminar H2-console (`S1`); secret JWT desde variable de entorno con fallback solo para dev y fallo en prod (`S2`); handler `DisabledException` → 401 (`S3`/`R1`); validar `usuario.activo` por request o acortar TTL (`S4`); guarda anti-autodesactivación y mantener ≥1 admin (`S5`).
2. **Tests nuevos (Fase 5):** G1 CRUD usuarios, G2 implosión, G3 login inactivo 401, G4 token vencido 401, G5 401 masivo; más regresión por fix (BOM duplicado 409, kardex saldo absoluto, merma).
3. **Doc (`docs/api/api-sprint1.md`):** corregir D1, D2, D3; reflejar cambio de permisos de unidades-de-medida a `PARAMETROS_SISTEMA_*`; reflejar requerimiento de segmento en kardex y permisos DESACTIVAR al cambiar estado en PUT.
4. **Plan de pulido Fase 1-4 actualizado:** incorporar hallazgos A7-A10, R1-R5, S3-S5 y los que ya constaban (ABC, GET readOnly, updateBom, BOM validaciones, kardex absoluto, matriz least-privilege P1).

---

**Conclusión:** el backend Sprint 1 está **funcionalmente completo** (todas las tareas de backend del cronograma implementadas). Pendiente para declararlo **"terminado"**: aplicar el plan de pulido (correctitud + seguridad + robustez) y cerrar los gaps de prueba G1-G5 y el despliegue/Docker (Sp-53).