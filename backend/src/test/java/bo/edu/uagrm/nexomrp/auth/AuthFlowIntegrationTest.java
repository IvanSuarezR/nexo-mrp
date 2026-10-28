package bo.edu.uagrm.nexomrp.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private TokenRevocadoRepository tokenRevocadoRepository;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        tokenRevocadoRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        Permiso permisoSeguridad = permisoRepository.save(new Permiso("SEGURIDAD", "CONSULTAR"));
        Permiso permisoArticulos = permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        permisoRepository.save(new Permiso("INVENTARIO", "EDITAR"));

        Rol adminRol = new Rol("ADMINISTRADOR");
        adminRol.setPermisos(Set.of(permisoSeguridad, permisoArticulos));
        adminRol = rolRepository.save(adminRol);

        Rol planificadorRol = new Rol("PLANIFICADOR");
        planificadorRol.setPermisos(Set.of(permisoArticulos));
        planificadorRol = rolRepository.save(planificadorRol);

        Usuario adminUser = new Usuario(
                "Administrador",
                "de prueba",
                "admin@nexomrp.test",
                passwordEncoder.encode("Admin123!")
        );
        adminUser.setRoles(Set.of(adminRol));
        usuarioRepository.save(adminUser);

        Usuario planificadorUser = new Usuario(
                "Planificador",
                "de prueba",
                "planificador@nexomrp.test",
                passwordEncoder.encode("Plan123!")
        );
        planificadorUser.setRoles(Set.of(planificadorRol));
        usuarioRepository.save(planificadorUser);
    }

    @Test
    void loginReturnsJwtAndCurrentUser() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"Admin123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.roles[0]").value("ADMINISTRADOR"))
                .andReturn();

        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        Jwt jwt = jwtDecoder.decode(token);
        assertEquals("nexomrp", jwt.getClaimAsString("iss"));
        assertNotNull(jwt.getId(), "El token debe incluir el claim jti");
        assertTrue(jwt.getClaimAsStringList("permisos").contains("INVENTARIO_EDITAR"),
                "El administrador debe recibir todos los permisos registrados");
    }

    @Test
    void loginRejectsInvalidCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"incorrecta"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Correo o contraseña incorrectos"));
    }

    @Test
    void loginIsTemporarilyLockedAfterFiveFailedAttempts() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"admin@nexomrp.test","password":"incorrecta"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"Admin123!"}
                                """))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.message")
                        .value("Acceso bloqueado temporalmente por demasiados intentos fallidos"));
    }

    @Test
    void logoutRevokesIssuedToken() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersEndpointAccessibleByAdmin() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"Admin123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void usersEndpointForbiddenForNonAdmin() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"planificador@nexomrp.test","password":"Plan123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String token = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanListRolesAndAssignMultipleRoles() throws Exception {
        String planToken = login("planificador@nexomrp.test", "Plan123!");
        mockMvc.perform(get("/api/roles")
                        .header("Authorization", "Bearer " + planToken))
                .andExpect(status().isForbidden());

        String adminToken = loginAdmin();
        mockMvc.perform(get("/api/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].permisos").isArray());

        Long planificadorId = usuarioRepository.findByEmailIgnoreCase("planificador@nexomrp.test")
                .orElseThrow().getId();
        Long planificadorRolId = rolRepository.findByNombre("PLANIFICADOR").orElseThrow().getId();
        Long adminRolId = rolRepository.findByNombre("ADMINISTRADOR").orElseThrow().getId();

        mockMvc.perform(put("/api/users/" + planificadorId + "/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"rolIds\":[%d,%d]}", planificadorRolId, adminRolId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(2));

        MvcResult relogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"planificador@nexomrp.test","password":"Plan123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles.length()").value(2))
                .andReturn();
        String promotedToken = JsonPath.read(relogin.getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + promotedToken))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanCreateAndEditRoleWithoutLosingAssignmentsOrOtherRolePermissions() throws Exception {
        String adminToken = loginAdmin();
        Long articuloPermissionId = permisoRepository.findAll().stream()
                .filter(permission -> "ARTICULOS".equals(permission.getModulo()))
                .findFirst().orElseThrow().getId();
        Long inventarioPermissionId = permisoRepository.findAll().stream()
                .filter(permission -> "INVENTARIO".equals(permission.getModulo()))
                .findFirst().orElseThrow().getId();

        mockMvc.perform(get("/api/roles/permisos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        MvcResult created = mockMvc.perform(post("/api/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Supervisor inventario","permisoIds":[%d,%d]}
                                """.formatted(articuloPermissionId, inventarioPermissionId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("SUPERVISOR_INVENTARIO"))
                .andExpect(jsonPath("$.permisos.length()").value(2))
                .andReturn();
        Long customRoleId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        Long planificadorId = usuarioRepository.findByEmailIgnoreCase("planificador@nexomrp.test")
                .orElseThrow().getId();
        mockMvc.perform(put("/api/users/" + planificadorId + "/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rolIds\":[%d]}".formatted(customRoleId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("SUPERVISOR_INVENTARIO"));

        mockMvc.perform(put("/api/roles/" + customRoleId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Supervisor inventario","permisoIds":[%d]}
                                """.formatted(inventarioPermissionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permisos.length()").value(1))
                .andExpect(jsonPath("$.permisos[0].authority").value("PERMISO_INVENTARIO_EDITAR"));

        mockMvc.perform(get("/api/users/" + planificadorId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("SUPERVISOR_INVENTARIO"));

        Jwt customRoleJwt = jwtDecoder.decode(login("planificador@nexomrp.test", "Plan123!"));
        assertTrue(customRoleJwt.getClaimAsStringList("permisos").contains("INVENTARIO_EDITAR"));
        assertFalse(customRoleJwt.getClaimAsStringList("permisos").contains("ARTICULOS_CONSULTAR"));

        Rol planificador = rolRepository.findAllWithPermisos().stream()
                .filter(role -> "PLANIFICADOR".equals(role.getNombre()))
                .findFirst().orElseThrow();
        assertEquals(1, planificador.getPermisos().size(), "Editar otro rol no debe alterar PLANIFICADOR");

        mockMvc.perform(put("/api/roles/" + planificador.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"PLANIFICADOR","permisoIds":[]}
                                """))
                .andExpect(status().isBadRequest());
        Rol unchangedPlanificador = rolRepository.findAllWithPermisos().stream()
                .filter(role -> "PLANIFICADOR".equals(role.getNombre()))
                .findFirst().orElseThrow();
        assertEquals(1, unchangedPlanificador.getPermisos().size(),
                "Una solicitud inválida no debe dejar el rol sin permisos");

        Long adminRoleId = rolRepository.findByNombre("ADMINISTRADOR").orElseThrow().getId();
        mockMvc.perform(put("/api/roles/" + adminRoleId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"ADMINISTRADOR","permisoIds":[%d]}
                                """.formatted(articuloPermissionId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Supervisor inventario","permisoIds":[%d]}
                                """.formatted(articuloPermissionId)))
                .andExpect(status().isConflict());
    }

    @Test
    void loginRejectsInactiveUser() throws Exception {
        Usuario inactive = new Usuario(
                "Inactivo",
                "de prueba",
                "inactivo@nexomrp.test",
                passwordEncoder.encode("Inact123!")
        );
        inactive.setActivo(false);
        usuarioRepository.save(inactive);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"inactivo@nexomrp.test","password":"Inact123!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("El usuario está desactivado: contacte al administrador"));
    }

    @Test
    void usersCrudFlow() throws Exception {
        String token = loginAdmin();
        Long planificadorRolId = rolRepository.findByNombre("PLANIFICADOR").orElseThrow().getId();

        MvcResult created = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"nombre":"Nuevo","apellido":"Usuario","email":"nuevo@nexomrp.test",
                                 "password":"Nuevo123!","passwordConfirmation":"Nuevo123!","rolIds":[%d]}
                                """, planificadorRolId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.roles[0]").value("PLANIFICADOR"))
                .andReturn();
        Long nuevoId = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"nombre":"Otro","apellido":"Usuario","email":"nuevo@nexomrp.test",
                                 "password":"Nuevo123!","passwordConfirmation":"Nuevo123!","rolIds":[%d]}
                                """, planificadorRolId)))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/api/users/" + nuevoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Nuevo2","apellido":"Actualizado","email":"nuevo2@nexomrp.test",
                                 "telefono":"70000000","password":"Simple12","passwordConfirmation":"Simple12",
                                 "activo":true,"rolIds":[%d]}
                                """.formatted(planificadorRolId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nuevo2"))
                .andExpect(jsonPath("$.apellido").value("Actualizado"))
                .andExpect(jsonPath("$.email").value("nuevo2@nexomrp.test"))
                .andExpect(jsonPath("$.telefono").value("70000000"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"nuevo2@nexomrp.test","password":"Simple12"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/users/" + nuevoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"nombre":"Nuevo2","apellido":"Actualizado","email":"nuevo2@nexomrp.test",
                                 "password":"Otra123","passwordConfirmation":"Distinta1",
                                 "activo":true,"rolIds":[%d]}
                                """, planificadorRolId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/users/" + nuevoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/" + nuevoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void adminCannotDeactivateSelf() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"Admin123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        Long adminId = ((Number) JsonPath.read(login.getResponse().getContentAsString(), "$.user.id")).longValue();

        mockMvc.perform(put("/api/users/" + adminId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Administrador","apellido":"de prueba","email":"admin@nexomrp.test",
                                 "activo":false,"rolIds":[]}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/users/" + adminId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/users/" + adminId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    void adminCanEditOwnEmailAndPassword() throws Exception {
        String token = loginAdmin();
        Long adminId = usuarioRepository.findByEmailIgnoreCase("admin@nexomrp.test").orElseThrow().getId();
        Long adminRolId = rolRepository.findByNombre("ADMINISTRADOR").orElseThrow().getId();

        mockMvc.perform(put("/api/users/" + adminId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"nombre":"Ivan","apellido":"Administrador","email":"ivan.admin@nexomrp.test",
                                 "telefono":"71111111","password":"Simple12","passwordConfirmation":"Simple12",
                                 "activo":true,"rolIds":[%d]}
                                """, adminRolId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Ivan"))
                .andExpect(jsonPath("$.email").value("ivan.admin@nexomrp.test"))
                .andExpect(jsonPath("$.telefono").value("71111111"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@nexomrp.test","password":"Admin123!"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ivan.admin@nexomrp.test","password":"Simple12"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.roles[0]").value("ADMINISTRADOR"));
    }

    @Test
    void updateOwnProfileRequiresCurrentPasswordWhenChangingPassword() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(put("/api/auth/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Administrador","apellido":"de prueba",
                                 "password":"Nueva1234","passwordConfirmation":"Nueva1234"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("La contraseña actual es obligatoria para cambiarla."));
    }

    @Test
    void updateOwnProfileRejectsIncorrectCurrentPassword() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(put("/api/auth/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Administrador","apellido":"de prueba",
                                 "currentPassword":"Incorrecta123!","password":"Nueva1234",
                                 "passwordConfirmation":"Nueva1234"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La contraseña actual no es correcta."));
    }

    @Test
    void updateOwnProfileReturnsNewTokenAfterPasswordChange() throws Exception {
        String tokenAnterior = loginAdmin();

        MvcResult actualizacion = mockMvc.perform(put("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenAnterior)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Administrador","apellido":"de prueba",
                                 "currentPassword":"Admin123!","password":"Nueva1234",
                                 "passwordConfirmation":"Nueva1234"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("admin@nexomrp.test"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        String tokenNuevo = JsonPath.read(
                actualizacion.getResponse().getContentAsString(), "$.accessToken");
        assertFalse(tokenNuevo.equals(tokenAnterior));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenAnterior))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tokenNuevo))
                .andExpect(status().isOk());
    }

    @Test
    void updateOwnProfileRejectsWeakPassword() throws Exception {
        String token = loginAdmin();

        mockMvc.perform(put("/api/auth/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Administrador","apellido":"de prueba",
                                 "currentPassword":"Admin123!","password":"password1",
                                 "passwordConfirmation":"password1"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "La contraseña debe tener 8-100 caracteres, incluir una letra y un número, y no ser común."));
    }

    @Test
    void privateEndpointsRequireAuthentication() throws Exception {
        List<String> endpoints = List.of(
                "/api/auth/me",
                "/api/users",
                "/api/roles",
                "/api/roles/permisos",
                "/api/articulos",
                "/api/almacenes",
                "/api/saldos",
                "/api/movimientos",
                "/api/boms",
                "/api/configuracion");

        for (String endpoint : endpoints) {
            mockMvc.perform(get(endpoint))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void tokenIsRejectedAfterUserDeactivated() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"planificador@nexomrp.test","password":"Plan123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String planificadorToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        Long planificadorId = ((Number) JsonPath.read(login.getResponse().getContentAsString(), "$.user.id")).longValue();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isOk());

        String adminToken = loginAdmin();
        mockMvc.perform(delete("/api/users/" + planificadorId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + planificadorToken))
                .andExpect(status().isUnauthorized());
    }

    private String loginAdmin() throws Exception {
        return login("admin@nexomrp.test", "Admin123!");
    }

    private String login(String email, String password) throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
