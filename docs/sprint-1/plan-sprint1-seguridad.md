# Plan: Alinear Seguridad del Backend con el Sprint 1 (Fase 1)

> Asignado a: agente implementador
> Revisión: agente revisor (read-only, solo pruebas en terminal)
> Fuente de verdad del esquema: `sprin1.sql.txt` (rev.2 corregida) — sección "Serguridad, Usuarios y Control de Acceso"

## Objetivo

Reemplazar el modelo de seguridad actual (`user_accounts` con columna `role`) por el modelo normalizado definido en el Sprint 1: tablas `usuario`, `rol`, `permiso`, `usuario_rol` y `rol_permiso`. El backend debe autenticar por email/contraseña (BCrypt + JWT HS256) y autorizar por **roles y permisos por módulo** (historia HU-03 del PDF), de modo que los endpoints se protejan con `@PreAuthorize`/`hasAuthority`.

Queda **fuera de esta fase** cualquier implementación de catálogo de artículos, BOM e inventarios (parámetros, calendario, unidades de medida, etc.). Solo se tocan las tablas y entidades del módulo de seguridad.

## Decisiones de diseño (confirmadas)

1. Modelo de seguridad = `sprin1.sql.txt` (`usuario`/`rol`/`permiso`/`usuario_rol`/`rol_permiso`).
2. Flyway es la fuente de verdad en el perfil `postgres` (`ddl-auto: validate`); las entidades JPA deben encajar byte a byte con el DDL (nombres de tabla, columnas, tipos, nullable).
3. Reemplazo radical de la migración `V1`: se elimina `V1__create_user_accounts.sql` y se crean `V1__seguridad.sql` + `V2__seguridad_seeds.sql`. Requiere reset de la BD dev (`docker compose down -v`).
4. El usuario administrador inicial se crea **en el seed SQL** (`admin@nexo.local` / `Admin123!` con hash BCrypt ya generado). Se elimina `BootstrapAdmin`.
5. Perfiles no afectados: `local` (H2, `ddl-auto: update`, Flyway OFF) y `test` (H2 mem, `create-drop`, Flyway OFF). Las migraciones se ejercitan solo en `postgres`.

## Convenciones del repositorio

- Paquete base: `bo.edu.uagrm.nexomrp`.
- Monolito modular: cada área funcional en su propio paquete (controlador, servicio, modelo, repositorio, DTO).
- Java con indentación de 4 espacios (`.editorconfig`).
- NO agregar comentarios al código salvo que existan ya en el bloque que se toca.
- Sin commits: el agente implementador no hace `git add/commit/push` salvo instrucción explícita.
- Mensajes de error en español, estilo actual (`ConflictException`, `NotFoundException`).

## Cambios en migraciones Flyway

Eliminar `backend/src/main/resources/db/migration/V1__create_user_accounts.sql`.

Crear:

### `backend/src/main/resources/db/migration/V1__seguridad.sql`

Esquema exacto (PostgreSQL 16/18 compatible, debe copiarse de `sprin1.sql.txt`):

- `usuario(id_usuario BIGINT GENERATED ALWAYS AS IDENTITY PK, nombre VARCHAR(100) NOT NULL, apellido VARCHAR(100) NOT NULL, email VARCHAR(150) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL, activo BOOLEAN NOT NULL DEFAULT TRUE, creado_en TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP)`.
- `rol(id_rol BIGINT GENERATED ALWAYS AS IDENTITY PK, nombre VARCHAR(50) NOT NULL UNIQUE)`.
- `permiso(id_permiso BIGINT GENERATED ALWAYS AS IDENTITY PK, modulo VARCHAR(50) NOT NULL, accion VARCHAR(50) NOT NULL, CONSTRAINT uq_modulo_accion UNIQUE(modulo, accion))`.
- `usuario_rol(id_usuario BIGINT NOT NULL, id_rol BIGINT NOT NULL, PK(id_usuario, id_rol), FK CASCADE a usuario y rol)`.
- `rol_permiso(id_rol BIGINT NOT NULL, id_permiso BIGINT NOT NULL, PK(id_rol, id_permiso), FK CASCADE a rol y permiso)`.

### `backend/src/main/resources/db/migration/V2__seguridad_seeds.sql`

Seed idéntico a `sprin1.sql.txt` (sección semilla):

- 5 roles: `ADMINISTRADOR`, `PLANIFICADOR`, `COMPRADOR`, `ALMACENERO`, `JEFE_PRODUCCION`.
- 24 permisos `(modulo, accion)`:
  - SEGURIDAD, PARAMETROS_SISTEMA, ARTICULOS, BOM, ALMACENES, INVENTARIO
  - cada uno con CREAR / EDITAR / DESACTIVAR / CONSULTAR (PARAMETROS_SISTEMA sin DESACTIVAR si se copia del script; mantener idéntico a `sprin1.sql.txt`).
- `rol_permiso` con el mismo criterio del script:
  - `ADMINISTRADOR` → todos los permisos.
  - `PLANIFICADOR` → `CONSULTAR` o módulos ARTICULOS/BOM/INVENTARIO.
  - `COMPRADOR` → INVENTARIO o `CONSULTAR`.
  - `ALMACENERO` → ALMACENES/INVENTARIO o `CONSULTAR`.
  - `JEFE_PRODUCCION` → `CONSULTAR` o ARTICULOS/BOM.
- Usuario admin:
  - `nombre='Administrador'`, `apellido='Sistema'`, `email='admin@nexo.local'`,
  - `password_hash='$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm'` (BCrypt de `Admin123!`), `activo=TRUE`.
- `usuario_rol`: admin → rol `ADMINISTRADOR`.

## Cambios en código Java

### Nuevo paquete `security` (`backend/src/main/java/bo/edu/uagrm/nexomrp/security/`)

Entidades JPA (mapeo snake_case explícito con `@Table`/`@Column`):

- `Usuario` → `usuario`
  - `@Id Long id` con `@GeneratedValue(strategy = GenerationType.IDENTITY)`.
  - `nombre`, `apellido`, `email` (unique), `passwordHash` → `password_hash`, `activo` → `boolean`, `creadoEn` → `creado_en`.
  - `@ManyToMany` `roles` vía join table `usuario_rol` (`@JoinTable(name="usuario_rol", joinColumns=@JoinColumn(name="id_usuario", referencedColumnName="id_usuario"), inverseJoinColumns=@JoinColumn(name="id_rol", referencedColumnName="id_rol"))`), `Set<Rol>`.
- `Rol` → `rol`: `idRol`, `nombre` unique; `@ManyToMany` `permisos` vía `rol_permiso` (`Set<Permiso>`).
- `Permiso` → `permiso`: `idPermiso`, `modulo`, `accion`.

Repositorios:

- `UsuarioRepository extends JpaRepository<Usuario, Long>` con `Optional<Usuario> findByEmailIgnoreCase(String email)` y `boolean existsByEmailIgnoreCase(String email)`. Cargar roles de forma eager (`@EntityGraph` o `@Query` con `JOIN FETCH`) para login y CRUD.
- `RolRepository extends JpaRepository<Rol, Long>` (`Optional<Rol> findByNombre(String nombre)`).
- `PermisoRepository extends JpaRepository<Permiso, Long>`.

DTOs (en `security/UsuarioDtos.java`, estilo de los record actuales):

- `CreateUsuarioRequest(nombre, apellido, email, password, Set<Long> rolIds)` con validaciones `@NotBlank`, `@Email`, `@Size`.
- `UpdateUsuarioRequest(nombre, apellido, activo, Set<Long> rolIds)`.
- `UsuarioResponse(id, nombre, apellido, email, activo, Set<String> roles, Instant creadoEn)`.
- `from(Usuario)`.

### Servicio `UsuarioService` (HU-02/03)

- `findAll()` ordenado por nombre, `findByEmail()`, `create(create)` (email único → `ConflictException`, BCrypt del password, asigna roles), `update(id, update)` (roles reasignados, activo).
- Transaccional como `UserService` actual.

### Controlador `UsuarioController` (`/api/users`)

Reemplaza a `UserController` (ahora en paquete `security`):

- `GET /api/users` → lista.
- `POST /api/users` → 201 + `Location`.
- `PUT /api/users/{id}` → actualización/desactivación.
- Restringido por `@PreAuthorize("hasRole('ADMINISTRADOR')")`.

### Auth (HU-01)

Adaptar lo existente en `auth`:

- `CustomUserDetailsService`: busca `Usuario` por email; construye `org.springframework.security.core.userdetails.User` with
  - authorities: `ROLE_<nombreRol>` para cada rol + `PERMISO_<modulo>_<accion>` por cada permiso.
  - `.disabled(!activo)`.
- `JwtTokenService.issue(Usuario)`:
  - claims `roles = List<String>` con nombres de rol,
  - claims `permisos = List<String>` con `"<modulo>_<accion>"`.
  - `subject = email`, `name = nombre + " " + apellido`.
- `JwtAuthenticationConverter` (SecurityConfig):
  - claim `roles` → prefijo `ROLE_` (como hoy),
  - claim `permisos` → prefijo `PERMISO_` (equivale a `hasAuthority("PERMISO_ARTICULOS_CREAR")`).
- `AuthDtos`: `CurrentUserResponse(id, nombre, apellido, email, Set roles)` y `LoginResponse` sin cambio estructural.
- `AuthService`: sin cambios de lógica; `findByEmail` pasa por `UsuarioService`.

### Config

- `SecurityConfig`: se mantiene, definir reglas de ejemplo por autoridad:
  - `/api/users/**` solo `hasRole('ADMINISTRADOR')` (mantener como hoy).
  - `/anyRequest().authenticated()`.
- `AppProperties`: eliminar el record `BootstrapAdmin` y su referencia (paquete `config`).

### Eliminar

- Paquete `user` completo: `UserAccount.java`, `UserRole.java`, `UserController.java`, `UserService.java`, `UserDtos.java`, `UserRepository.java`.
- `BootstrapAdmin.java` (paquete `bootstrap`).

### Transversal de configuración

- `application.yml`: quitar bloque `app.bootstrap-admin`.
- `.env.example`: quitar `NEXO_ADMIN_*`, conservar `POSTGRES_DB`/`USER`/`PASSWORD` y `JWT_SECRET`.
- `compose.yaml`: eliminar las variables `NEXO_ADMIN_*` del servicio `backend`.
- `docs/api/api-sprint1.md`: actualizar ejemplos si referencian `full_name`/`role` único (usar `nombre`/`apellido`/`roles`).

## Pruebas

Modificar `backend/src/test/java/bo/edu/uagrm/nexomrp/auth/AuthFlowIntegrationTest.java`:

- `setUp`: crear usuario admin con rol `ADMINISTRADOR` y sus permisos (usar las nuevas entidades y repos).
- Test login → JWT con `roles` y `permisos`.
- Test login con credenciales inválidas → 401 con el mensaje actual.
- Test `GET /api/users` autenticado como admin → 200; sin token → 401.
- Nuevo test: usuario sin rol administrador (ej. `PLANIFICADOR`) → `GET /api/users` devuelve 403.

`NexoMrpBackendApplicationTests` (contextLoads) debe seguir pasando.

## Verificación (revisor)

1. `cd backend && .\mvnw.cmd -B -ntp test` — todo verde.
2. `rg -n "UserAccount|UserRole|BootstrapAdmin|full_name|bootstrap-admin" backend/` — sin referencias residuales.
3. Confirmar que el perfil `test` (H2 create-drop) genera exactamente las tablas de seguridad.
4. (Opcional, si docker responde) `docker compose up -d postgres` + `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=postgres` para validar Flyway y `ddl-auto: validate`.

## Criterios de aceptación

- Flyway aplica `V1__seguridad.sql` y `V2__seguridad_seeds.sql` sin errores en PostgreSQL.
- Login de `admin@nexo.local` / `Admin123!` devuelve JWT con roles y permisos.
- `/api/users` solo accesible para `ADMINISTRADOR`; demás roles reciben 403.
- CRUD de usuarios (crear, editar, desactivar) con asignación de roles funciona y mantiene email único.
- Sin referencias a `user.*`, `BootstrapAdmin` o `NEXO_ADMIN_*` en el backend.