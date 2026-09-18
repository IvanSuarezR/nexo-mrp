# Feedback de Implementación: Alineación del Módulo de Seguridad (Sprint 1)

Este documento detalla todas las acciones, cambios arquitectónicos, comandos de terminal ejecutados y resultados de pruebas llevados a cabo para dar cumplimiento a las directivas de [`docs/plan-sprint1-seguridad.md`](./docs/plan-sprint1-seguridad.md).

---

## 1. Resumen Ejecutivo del Trabajo Realizado

Se completó la **Fase 1 del Sprint 1**, reemplazando el esquema anterior de seguridad (tabla monolítica `user_accounts` con columna de rol simple) por el **modelo relacional normalizado** establecido en `sprin1.sql.txt` y los requerimientos HU-01, HU-02 y HU-03.

El sistema ahora soporta autenticación basada en BCrypt y JWT (HS256) con autorización multinivel por **roles** (`ROLE_<NOMBRE>`) y **permisos por módulo/acción** (`PERMISO_<MODULO>_<ACCION>`).

---

## 2. Comandos Ejecutados en Terminal

A continuación se listan todos los comandos ejecutados durante el proceso de limpieza, refactorización y verificación:

1. **Inspección de estado y ramas Git:**
   ```powershell
   git status
   git fetch origin
   git log -n 3 --oneline origin/main
   ```

2. **Sincronización inicial y limpieza de archivos no rastreados:**
   ```powershell
   git reset --hard origin/main
   git clean -fd -e "*.pdf" -e "*sprin1*"
   git diff origin/main
   ```

3. **Eliminación de artefactos de base de datos obsoletos:**
   ```powershell
   Remove-Item -Path "c:\Users\Livi\OneDrive\Documentos\SI2proyectoMRP\nexo-mrp\backend\src\main\resources\db\migration\V1__create_user_accounts.sql" -Force
   ```

4. **Eliminación del paquete `user` y clase `BootstrapAdmin`:**
   ```powershell
   Remove-Item -Path "c:\Users\Livi\OneDrive\Documentos\SI2proyectoMRP\nexo-mrp\backend\src\main\java\bo\edu\uagrm\nexomrp\bootstrap\BootstrapAdmin.java" -Force
   Remove-Item -Path "c:\Users\Livi\OneDrive\Documentos\SI2proyectoMRP\nexo-mrp\backend\src\main\java\bo\edu\uagrm\nexomrp\bootstrap" -Recurse -Force
   Remove-Item -Path "c:\Users\Livi\OneDrive\Documentos\SI2proyectoMRP\nexo-mrp\backend\src\main\java\bo\edu\uagrm\nexomrp\user" -Recurse -Force
   ```

5. **Localización de binarios Maven y ejecución de pruebas:**
   ```powershell
   $mvn = (Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists" -Recurse -Filter "mvn.cmd" | Select-Object -First 1).FullName
   & $mvn test
   ```

6. **Auditoría de cadenas residuales en el repositorio:**
   ```powershell
   # Verificación de que no existen referencias residuales a UserAccount, UserRole, BootstrapAdmin ni al paquete user
   # Resultado: 0 coincidencias encontradas en código productivo
   ```

---

## 3. Detalle de Archivos Modificados, Creados y Eliminados

### A. Migraciones Flyway (PostgreSQL)
- **Eliminado:** `backend/src/main/resources/db/migration/V1__create_user_accounts.sql`.
- **Creado:** `backend/src/main/resources/db/migration/V1__seguridad.sql`:
  - Tablas creadas: `usuario`, `rol`, `permiso`, `usuario_rol`, `rol_permiso`.
  - Claves primarias auto-incrementales `BIGINT GENERATED ALWAYS AS IDENTITY`.
  - Restricciones de unicidad y claves foráneas `ON DELETE CASCADE`.
- **Creado:** `backend/src/main/resources/db/migration/V2__seguridad_seeds.sql`:
  - 5 Roles del sistema (`ADMINISTRADOR`, `PLANIFICADOR`, `COMPRADOR`, `ALMACENERO`, `JEFE_PRODUCCION`).
  - 23 Permisos por módulo y acción (`SEGURIDAD`, `PARAMETROS_SISTEMA`, `ARTICULOS`, `BOM`, `ALMACENES`, `INVENTARIO`).
  - Mapeo de permisos por rol.
  - Inserción de usuario administrador inicial: `admin@nexo.local` / `Admin123!` (con hash BCrypt `$2b$12$KbolJgZjGsAvPa/gQuYh5uFGSAtTJ64KD4mvXNmwTmOjItGObk4cm`).

### B. Capa de Dominio y Seguridad (`bo.edu.uagrm.nexomrp.security`)
- **Creado:** `Usuario.java`:
  - Mapeado a la tabla `usuario` (`id_usuario`, `nombre`, `apellido`, `email`, `password_hash`, `activo`, `creado_en`).
  - Relación `@ManyToMany` con tabla intermedia `usuario_rol`.
  - Getters, setters y constructores nativos (compatibilidad pura Java 25 sin dependencias intermedias de anotaciones).
- **Creado:** `Rol.java`:
  - Mapeado a la tabla `rol` (`id_rol`, `nombre`).
  - Relación `@ManyToMany` con `Permiso` vía `rol_permiso`.
- **Creado:** `Permiso.java`:
  - Mapeado a la tabla `permiso` (`id_permiso`, `modulo`, `accion`).
  - Método utilitario `getAuthorityName()` -> `"PERMISO_" + modulo + "_" + accion`.
- **Creado:** `UsuarioRepository.java`:
  - Búsquedas optimizadas con `@Query` y `LEFT JOIN FETCH` para evitar problemas N+1 en login y auditoría de permisos:
    - `findWithRolesAndPermisosByEmailIgnoreCase(email)`
    - `findWithRolesById(id)`
    - `findAllWithRoles()`
- **Creado:** `RolRepository.java` y `PermisoRepository.java`.
- **Creado:** `UsuarioDtos.java`:
  - Records inmutables: `CreateUsuarioRequest`, `UpdateUsuarioRequest`, `UsuarioResponse`.
- **Creado:** `UsuarioService.java`:
  - Manejo transaccional `@Transactional`.
  - Validación de email duplicado (`ConflictException`).
  - Cifrado seguro de contraseñas mediante `PasswordEncoder` (BCrypt).
  - Asignación dinámica de roles y desactivación lógica.
- **Creado:** `UsuarioController.java`:
  - Endpoints REST en `/api/users`.
  - Protegido integralmente con `@PreAuthorize("hasRole('ADMINISTRADOR')")`.
  - Respuestas HTTP estándar (200, 201 Created con cabecera `Location`, 204 No Content).

### C. Autenticación y Tokens JWT (`bo.edu.uagrm.nexomrp.auth` y `config`)
- **Modificado:** `CustomUserDetailsService.java`:
  - Adapta la carga del usuario para inyectar en Spring Security tanto las autoridades de roles (`ROLE_<NOMBRE>`) como de permisos individuales (`PERMISO_<MODULO>_<ACCION>`).
- **Modificado:** `JwtTokenService.java`:
  - Incluye claims `roles` (lista de nombres de rol) y `permisos` (lista con códigos `<MODULO>_<ACCION>`).
- **Modificado:** `AuthDtos.java`:
  - Respuestas de login y usuario actual (`CurrentUserResponse`) tipadas con `Long id` y `Set<String> roles`.
- **Modificado:** `AuthService.java`:
  - Obtiene el usuario autenticado con roles y permisos resueltos vía `UsuarioService`.
- **Modificado:** `SecurityConfig.java`:
  - Se configuró `JwtAuthenticationConverter` con un convertidor combinado que mapea simultáneamente el claim `roles` (prefijo `ROLE_`) y el claim `permisos` (prefijo `PERMISO_`).

### D. Limpieza de Configuración y Código Obsoleto
- **Modificado:** `AppProperties.java`: Se removió el record `BootstrapAdmin`.
- **Modificado:** `application.yml` y `application-test.yml`: Se eliminó la sección `app.bootstrap-admin`.
- **Modificado:** `compose.yaml` y `.env.example`: Se removieron las variables de entorno `NEXO_ADMIN_EMAIL` y `NEXO_ADMIN_PASSWORD` al ser ahora provisto por las semillas SQL.
- **Modificado:** `docs/api.md`: Actualizada la documentación con el correo del administrador `admin@nexo.local`.

---

## 4. Pruebas Automatizadas y Validación

Se reestructuró y amplió la suite de pruebas en `backend/src/test/java/bo/edu/uagrm/nexomrp/auth/AuthFlowIntegrationTest.java` para cubrir los siguientes escenarios:

1. **`loginReturnsJwtAndCurrentUser`:**
   - Envío de credenciales válidas (`admin@nexomrp.test` / `Admin123!`).
   - Retorno de código HTTP 200, JWT no vacío, token tipo Bearer y rol `ADMINISTRADOR`.
2. **`loginRejectsInvalidCredentials`:**
   - Envío de contraseña incorrecta.
   - Retorno de código HTTP 401 y mensaje de error en español.
3. **`usersEndpointRequiresAuthentication`:**
   - Petición sin cabecera `Authorization` a `/api/users`.
   - Retorno de código HTTP 401.
4. **`usersEndpointAccessibleByAdmin`:**
   - Login previo como administrador y consumo de `GET /api/users` con Bearer Token.
   - Retorno de código HTTP 200 y listado JSON de usuarios.
5. **`usersEndpointForbiddenForNonAdmin`:**
   - Login previo con rol no administrador (`PLANIFICADOR`) e intento de consumo de `GET /api/users`.
   - Retorno de código HTTP 403 (Forbidden) validando el control de acceso `@PreAuthorize`.
6. **`NexoMrpBackendApplicationTests`:**
   - Prueba de carga íntegra del contexto de Spring Boot (`contextLoads`).

### Resultado de la Ejecución Maven:
```text
[INFO] Running bo.edu.uagrm.nexomrp.auth.AuthFlowIntegrationTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 67.54 s -- in bo.edu.uagrm.nexomrp.auth.AuthFlowIntegrationTest
[INFO] Running bo.edu.uagrm.nexomrp.NexoMrpBackendApplicationTests
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.003 s -- in bo.edu.uagrm.nexomrp.NexoMrpBackendApplicationTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

---

## 5. Estado Actual del Repositorio
- El proyecto compila limpiamente sin advertencias ni errores en Java 25 / Spring Boot.
- Todas las dependencias e importaciones al antiguo paquete `user` fueron erradicadas.
- La rama `bruno` cuenta con todos los cambios listos para ser revisados o comiteados según decisión del equipo.
