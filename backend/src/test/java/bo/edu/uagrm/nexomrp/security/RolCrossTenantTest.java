package bo.edu.uagrm.nexomrp.security;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.Set;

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
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

/**
 * Pruebas de integración para aislamiento de roles por empresa (H-01 / H-02):
 * 1. Admin B no puede editar roles de sistema (404 Not Found).
 * 2. Admin B crea rol para su empresa; Admin A no lo ve ni lo puede editar.
 * 3. Admin B no puede asignar a un usuario suyo un rol perteneciente a Empresa A.
 * 4. Admin B no puede crear roles con nombres reservados del sistema (409 Conflict).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class RolCrossTenantTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RolRepository rolRepository;
    @Autowired private PermisoRepository permisoRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String tokenAdminA;
    private String tokenAdminB;
    private Long idRolPlanificador;
    private Long idAdminB;

    @BeforeEach
    void setUp() throws Exception {
        if (permisoRepository.count() == 0) {
            permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        }

        Rol rolAdmin = rolRepository.findByNombre("ADMINISTRADOR").orElseGet(() -> {
            Rol r = new Rol("ADMINISTRADOR");
            r.setPermisos(new HashSet<>(permisoRepository.findAll()));
            return rolRepository.save(r);
        });

        Rol rolPlan = rolRepository.findByNombre("PLANIFICADOR").orElseGet(() -> {
            Rol r = new Rol("PLANIFICADOR");
            r.setPermisos(new HashSet<>(permisoRepository.findAll()));
            return rolRepository.save(r);
        });
        idRolPlanificador = rolPlan.getId();

        long suffix = System.nanoTime();
        String emailAdminA = "adminA_" + suffix + "@test.com";
        String emailAdminB = "adminB_" + suffix + "@test.com";

        Usuario adminA = new Usuario("AdminA", "EmpA", emailAdminA, passwordEncoder.encode("Pass123!"));
        adminA.setEmpresaId(1L);
        adminA.setRoles(Set.of(rolAdmin));
        usuarioRepository.save(adminA);

        Usuario adminB = new Usuario("AdminB", "EmpB", emailAdminB, passwordEncoder.encode("Pass123!"));
        adminB.setEmpresaId(2L);
        adminB.setRoles(Set.of(rolAdmin));
        adminB = usuarioRepository.save(adminB);
        idAdminB = adminB.getId();

        tokenAdminA = login(emailAdminA, "Pass123!");
        tokenAdminB = login(emailAdminB, "Pass123!");
    }

    @Test
    @DisplayName("Admin B no puede modificar rol global del sistema (debe retornar 404)")
    void adminEmpresaB_modificarRolGlobal_deberiaRetornar404() throws Exception {
        Long permisoId = permisoRepository.findAll().get(0).getId();
        mockMvc.perform(put("/api/roles/" + idRolPlanificador)
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"PLANIFICADOR_MUTADO\",\"permisoIds\":[%d]}", permisoId)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Admin B crea rol para su empresa; Admin A no lo ve ni lo puede editar")
    void adminB_creaRolParaSuEmpresa_adminANoLoVeNiLoEdita() throws Exception {
        Long permisoId = permisoRepository.findAll().get(0).getId();
        String nombreRolB = "OPERADOR_B_" + System.nanoTime();

        // 1. Admin B crea rol personalizado
        MvcResult createResult = mockMvc.perform(post("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"%s\",\"permisoIds\":[%d]}", nombreRolB, permisoId)))
                .andExpect(status().isCreated())
                .andReturn();

        Long idRolB = ((Number) JsonPath.read(createResult.getResponse().getContentAsString(), "$.id")).longValue();

        // 2. Admin B sí lo ve en su lista
        mockMvc.perform(get("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", hasItem(nombreRolB)));

        // 3. Admin A NO lo ve en su lista
        mockMvc.perform(get("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", not(hasItem(nombreRolB))));

        // 4. Admin A intenta modificar el rol de Empresa B -> 404 Not Found
        mockMvc.perform(put("/api/roles/" + idRolB)
                .header("Authorization", "Bearer " + tokenAdminA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"HACKEADO\",\"permisoIds\":[%d]}", permisoId)))
                .andExpect(status().isNotFound());

        // 5. Admin B sí puede editar su propio rol
        mockMvc.perform(put("/api/roles/" + idRolB)
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"%s_EDITADO\",\"permisoIds\":[%d]}", nombreRolB, permisoId)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Solo se elimina un rol propio que nadie use: ni el de sistema ni el de otra empresa")
    void adminB_eliminaSuRolSinUsuarios_yNingunOtro() throws Exception {
        Long permisoId = permisoRepository.findAll().get(0).getId();
        String nombreRolB = "TEMPORAL_B_" + System.nanoTime();
        MvcResult creado = mockMvc.perform(post("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"%s\",\"permisoIds\":[%d]}", nombreRolB, permisoId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long idRolB = ((Number) JsonPath.read(creado.getResponse().getContentAsString(), "$.id")).longValue();

        mockMvc.perform(delete("/api/roles/" + idRolPlanificador)
                .header("Authorization", "Bearer " + tokenAdminB))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/roles/" + idRolB)
                .header("Authorization", "Bearer " + tokenAdminA))
                .andExpect(status().isNotFound());

        // Con alguien usándolo no se borra
        Usuario adminB = usuarioRepository.findById(idAdminB).orElseThrow();
        java.util.Set<Rol> rolesOriginales = new java.util.HashSet<>(
                usuarioRepository.findGlobalByIdForSuperAdmin(idAdminB).orElseThrow().getRoles());
        java.util.Set<Rol> conElNuevo = new java.util.HashSet<>(rolesOriginales);
        conElNuevo.add(rolRepository.findById(idRolB).orElseThrow());
        adminB.setRoles(conElNuevo);
        usuarioRepository.save(adminB);
        mockMvc.perform(delete("/api/roles/" + idRolB)
                .header("Authorization", "Bearer " + tokenAdminB))
                .andExpect(status().isConflict());

        adminB.setRoles(rolesOriginales);
        usuarioRepository.save(adminB);
        mockMvc.perform(delete("/api/roles/" + idRolB)
                .header("Authorization", "Bearer " + tokenAdminB))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", not(hasItem(nombreRolB))));
    }

    @Test
    @DisplayName("Admin B no puede asignar a un usuario suyo un rol de Empresa A (debe retornar 404)")
    void adminB_noPuedeAsignarRolDeEmpresaA_aUsuarioSuyo() throws Exception {
        Long permisoId = permisoRepository.findAll().get(0).getId();
        String nombreRolA = "CUSTOM_A_" + System.nanoTime();

        // 1. Admin A crea rol para Empresa A
        MvcResult createA = mockMvc.perform(post("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"%s\",\"permisoIds\":[%d]}", nombreRolA, permisoId)))
                .andExpect(status().isCreated())
                .andReturn();

        Long idRolA = ((Number) JsonPath.read(createA.getResponse().getContentAsString(), "$.id")).longValue();

        // 2. Admin B intenta asignar idRolA a su propio usuario -> 404 Not Found
        mockMvc.perform(put("/api/users/" + idAdminB + "/roles")
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"rolIds\":[%d]}", idRolA)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Admin B no puede crear rol con nombre reservado del sistema (debe retornar 409)")
    void adminB_noPuedeCrearRolConNombreReservado() throws Exception {
        Long permisoId = permisoRepository.findAll().get(0).getId();

        mockMvc.perform(post("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"ADMINISTRADOR\",\"permisoIds\":[%d]}", permisoId)))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/roles")
                .header("Authorization", "Bearer " + tokenAdminB)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"nombre\":\"SUPER_ADMIN\",\"permisoIds\":[%d]}", permisoId)))
                .andExpect(status().isConflict());
    }

    private String login(String email, String pass) throws Exception {
        String json = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, pass);
        MvcResult r = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
    }
}
