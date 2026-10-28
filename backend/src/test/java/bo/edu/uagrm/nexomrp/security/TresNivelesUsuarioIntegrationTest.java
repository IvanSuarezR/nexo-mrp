package bo.edu.uagrm.nexomrp.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryTokenRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.PreferenciaNotificacionRepository;

/**
 * HU-49 · Gestión de tres niveles de usuarios: Super Admin de plataforma, Admin de empresa y
 * usuarios regulares. Cada prueba indica el criterio de aceptación que cubre.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TresNivelesUsuarioIntegrationTest {

    private static final String CLAVE = "Pass123!x";

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private PermisoRepository permisoRepository;
    @Autowired private NotificacionRepository notificacionRepository;
    @Autowired private PreferenciaNotificacionRepository preferenciaRepository;
    @Autowired private PasswordRecoveryTokenRepository recoveryTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Rol rolAdmin;
    private Rol rolAlmacenero;
    private Rol rolSuperAdmin;
    private Long idRegularEmpresa1;
    private Long idAdminEmpresa1;
    private String tokenSuperAdmin;
    private String tokenAdmin1;
    private String tokenAdmin2;
    private String tokenRegular1;

    @BeforeEach
    void setUp() throws Exception {
        limpiar();
        Permiso consultarArticulos = permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        Permiso consultarSeguridad = permisoRepository.save(new Permiso("SEGURIDAD", "CONSULTAR"));

        rolAdmin = new Rol(RolBaseService.ADMINISTRADOR);
        rolAdmin.setPermisos(new HashSet<>(Set.of(consultarArticulos, consultarSeguridad)));
        rolAdmin = rolRepository.save(rolAdmin);
        rolAlmacenero = new Rol("ALMACENERO");
        rolAlmacenero.setPermisos(new HashSet<>(Set.of(consultarArticulos)));
        rolAlmacenero = rolRepository.save(rolAlmacenero);
        rolSuperAdmin = rolRepository.save(new Rol(RolBaseService.SUPER_ADMIN));

        idAdminEmpresa1 = crearUsuario("admin1@empresa1.test", 1L, rolAdmin).getId();
        crearUsuario("admin2@empresa2.test", 2L, rolAdmin);
        idRegularEmpresa1 = crearUsuario("almacen1@empresa1.test", 1L, rolAlmacenero).getId();
        Usuario superAdmin = new Usuario("Super", "Admin", "root@plataforma.test", passwordEncoder.encode(CLAVE));
        superAdmin.setTipoUsuario(RolBaseService.SUPER_ADMIN);
        superAdmin.setRoles(new HashSet<>(Set.of(rolSuperAdmin)));
        usuarioRepository.save(superAdmin);

        tokenSuperAdmin = token("root@plataforma.test");
        tokenAdmin1 = token("admin1@empresa1.test");
        tokenAdmin2 = token("admin2@empresa2.test");
        tokenRegular1 = token("almacen1@empresa1.test");
    }

    @AfterEach
    void tearDown() {
        limpiar();
    }

    @Test
    @DisplayName("Criterios 1 y 10: la sesión informa el nivel de cada cuenta")
    void cadaSesionInformaSuNivel() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nivel").value("SUPER_ADMIN"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nivel").value("ADMIN"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenRegular1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nivel").value("USUARIO"));
        mockMvc.perform(get("/api/users").header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'almacen1@empresa1.test')].nivel").value("USUARIO"));
    }

    @Test
    @DisplayName("Criterio 2: el Super Admin opera la plataforma pero no los datos operativos")
    void superAdminNoAccedeADatosOperativos() throws Exception {
        mockMvc.perform(get("/api/saas/superadmin/tenants").header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/articulos").header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("plataforma")));
        mockMvc.perform(get("/api/articulos").header("Authorization", bearer(tokenSuperAdmin))
                        .header("X-Tenant-Id", "1"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/mrp/corridas").header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isForbidden());

        String usuarios = mockMvc.perform(get("/api/users").header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(usuarios.contains("root@plataforma.test"));
        assertFalse(usuarios.contains("@empresa1.test"), "No debe listar usuarios de empresas");
        mockMvc.perform(get("/api/users/" + idRegularEmpresa1).header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Criterio 3: el Admin crea, consulta, edita y desactiva usuarios de su empresa")
    void adminGestionaUsuariosDeSuEmpresa() throws Exception {
        String creado = mockMvc.perform(post("/api/users").header("Authorization", bearer(tokenAdmin1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usuarioJson("nuevo@empresa1.test", rolAlmacenero.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nivel").value("USUARIO"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(creado, "$.id");

        mockMvc.perform(get("/api/users/" + id).header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/users/" + id).header("Authorization", bearer(tokenAdmin1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Ana\",\"apellido\":\"Editada\",\"email\":\"nuevo@empresa1.test\","
                                + "\"rolIds\":[" + rolAlmacenero.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apellido").value("Editada"));
        mockMvc.perform(delete("/api/users/" + id).header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/" + id).header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @DisplayName("Criterio 4: el Admin no puede crear ni promover cuentas a Super Admin")
    void adminNoCreaNiPromueveSuperAdmin() throws Exception {
        mockMvc.perform(post("/api/users").header("Authorization", bearer(tokenAdmin1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usuarioJson("intruso@empresa1.test", rolSuperAdmin.getId())))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/users/" + idRegularEmpresa1 + "/roles").header("Authorization", bearer(tokenAdmin1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rolIds\":[" + rolSuperAdmin.getId() + "]}"))
                .andExpect(status().isNotFound());
        String roles = mockMvc.perform(get("/api/roles").header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertFalse(roles.contains(RolBaseService.SUPER_ADMIN), "El Admin no debe ver el rol SUPER_ADMIN");
    }

    @Test
    @DisplayName("Criterio 5: el usuario regular solo accede a lo que permiten sus roles")
    void usuarioRegularSoloAccedeASusPermisos() throws Exception {
        mockMvc.perform(get("/api/articulos").header("Authorization", bearer(tokenRegular1)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users").header("Authorization", bearer(tokenRegular1)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users").header("Authorization", bearer(tokenRegular1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usuarioJson("otro@empresa1.test", rolAlmacenero.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Criterio 6: una solicitud sobre otra empresa se rechaza sin revelar sus datos")
    void solicitudSobreOtraEmpresaSeRechaza() throws Exception {
        String inexistente = mockMvc.perform(get("/api/users/999999").header("Authorization", bearer(tokenAdmin2)))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        String ajeno = mockMvc.perform(get("/api/users/" + idRegularEmpresa1).header("Authorization", bearer(tokenAdmin2)))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
        assertFalse(ajeno.contains("almacen1@empresa1.test"));
        assertTrue(ajeno.contains("Usuario no encontrado") && inexistente.contains("Usuario no encontrado"),
                "Lo ajeno y lo inexistente responden igual");
        mockMvc.perform(delete("/api/users/" + idRegularEmpresa1).header("Authorization", bearer(tokenAdmin2)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Criterio 8: ninguna respuesta incluye contraseñas ni sus hashes")
    void respuestasSinContrasenas() throws Exception {
        String lista = mockMvc.perform(get("/api/users").header("Authorization", bearer(tokenAdmin1)))
                .andReturn().getResponse().getContentAsString();
        String detalle = mockMvc.perform(get("/api/users/" + idRegularEmpresa1).header("Authorization", bearer(tokenAdmin1)))
                .andReturn().getResponse().getContentAsString();
        String yo = mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenAdmin1)))
                .andReturn().getResponse().getContentAsString();
        for (String cuerpo : List.of(lista, detalle, yo)) {
            assertFalse(cuerpo.toLowerCase().contains("password"), cuerpo);
            assertFalse(cuerpo.contains("$2a$") || cuerpo.contains("$2b$"), "No debe exponer hashes BCrypt");
        }
    }

    @Test
    @DisplayName("Criterio 9: la desactivación corta la sesión y siempre queda un Admin activo")
    void desactivacionCortaSesionYConservaUnAdmin() throws Exception {
        mockMvc.perform(delete("/api/users/" + idRegularEmpresa1).header("Authorization", bearer(tokenAdmin1)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/articulos").header("Authorization", bearer(tokenRegular1)))
                .andExpect(status().isUnauthorized());

        // El único Admin de la empresa 1 no puede quedar inactivo ni perder el rol.
        mockMvc.perform(put("/api/users/" + idAdminEmpresa1 + "/roles").header("Authorization", bearer(tokenAdmin1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rolIds\":[" + rolAlmacenero.getId() + "]}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Criterio 7 y plataforma: el Super Admin crea cuentas de plataforma y no se queda sin ninguna")
    void superAdminAdministraCuentasDePlataforma() throws Exception {
        String creada = mockMvc.perform(post("/api/users").header("Authorization", bearer(tokenSuperAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usuarioJson("soporte@plataforma.test", rolSuperAdmin.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nivel").value("SUPER_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(creada, "$.id");

        mockMvc.perform(put("/api/users/" + id + "/roles").header("Authorization", bearer(tokenSuperAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rolIds\":[" + rolAdmin.getId() + "]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/users/" + id).header("Authorization", bearer(tokenSuperAdmin)))
                .andExpect(status().isNoContent());
        Long idRoot = usuarioRepository.findByEmailIgnoreCase("root@plataforma.test").orElseThrow().getId();
        String otroToken = token("soporte@plataforma.test", false);
        assertTrue(otroToken == null, "La cuenta desactivada ya no inicia sesión");
        mockMvc.perform(put("/api/users/" + idRoot).header("Authorization", bearer(tokenSuperAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Super\",\"apellido\":\"Admin\",\"email\":\"root@plataforma.test\",\"activo\":false}"))
                .andExpect(status().isConflict());
    }

    private Usuario crearUsuario(String email, Long empresaId, Rol rol) {
        Usuario usuario = new Usuario("Nombre", "Apellido", email, passwordEncoder.encode(CLAVE));
        usuario.setEmpresaId(empresaId);
        usuario.setRoles(new HashSet<>(Set.of(rol)));
        return usuarioRepository.save(usuario);
    }

    private String usuarioJson(String email, Long rolId) {
        return "{\"nombre\":\"Ana\",\"apellido\":\"Prueba\",\"email\":\"" + email + "\",\"password\":\"" + CLAVE
                + "\",\"passwordConfirmation\":\"" + CLAVE + "\",\"rolIds\":[" + rolId + "]}";
    }

    private String token(String email) throws Exception {
        return token(email, true);
    }

    private String token(String email, boolean debeIngresar) throws Exception {
        var resultado = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + CLAVE + "\"}"))
                .andReturn().getResponse();
        if (resultado.getStatus() != 200) {
            if (debeIngresar) {
                throw new IllegalStateException("No se pudo iniciar sesión con " + email + ": " + resultado.getStatus());
            }
            return null;
        }
        return JsonPath.read(resultado.getContentAsString(), "$.accessToken");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private void limpiar() {
        for (Long empresa : List.of(1L, 2L)) {
            TenantContext.setTenantId(empresa);
            try {
                notificacionRepository.deleteAll();
            } finally {
                TenantContext.clear();
            }
        }
        notificacionRepository.deleteAll();
        preferenciaRepository.deleteAll();
        recoveryTokenRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();
    }
}
