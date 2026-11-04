package bo.edu.uagrm.nexomrp.ayuda;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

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
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolBaseService;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * Asistente del manual: cada nivel y cada rol reciben solo las tareas a su alcance, y cuando una tarea
 * no lo está se explica el motivo correcto (nivel, permiso o plan). El Super Admin y los roles con el
 * permiso adecuado nunca reciben un "no tienes permiso" por error.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AsistenteAyudaIntegrationTest {

    private static final AtomicLong SECUENCIA = new AtomicLong(9100);
    private static final String CLAVE = "Password123!";

    @Autowired private MockMvc mockMvc;
    @Autowired private PlanSuscripcionRepository planes;
    @Autowired private EmpresaRepository empresas;
    @Autowired private RolRepository roles;
    @Autowired private PermisoRepository permisos;
    @Autowired private RolBaseService rolBaseService;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordEncoder passwordEncoder;

    private Empresa empresa;
    private String tokenAdmin;
    private String tokenAlmacenero;

    @BeforeEach
    void registrarEmpresaConPlanGratis() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        PlanSuscripcion gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow();
        String cuerpo = mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nit":"NIT-AYUDA-%d","razonSocial":"Taller Ayuda %d","planId":%d,
                                 "adminNombre":"Ana","adminApellido":"Admin","adminEmail":"admin-%d@ayuda.test",
                                 "adminPassword":"%s"}
                                """.formatted(n, n, gratis.getId(), n, CLAVE)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        tokenAdmin = JsonPath.read(cuerpo, "$.accessToken");
        empresa = empresas.findByNit("NIT-AYUDA-" + n).orElseThrow();

        rolBaseService.asegurarPermisosBase();
        Rol almacenero = new Rol("ALMACEN_AYUDA_" + n);
        almacenero.setEmpresaId(empresa.getId());
        almacenero.setPermisos(new HashSet<>(List.of(
                permiso("INVENTARIO", "CONSULTAR"), permiso("INVENTARIO", "CREAR"),
                permiso("ALMACENES", "CONSULTAR"), permiso("ARTICULOS", "CONSULTAR"))));
        almacenero = roles.save(almacenero);
        Usuario persona = new Usuario("Luis", "Almacen", "almacen-" + n + "@ayuda.test", passwordEncoder.encode(CLAVE));
        persona.setEmpresaId(empresa.getId());
        persona.setRoles(new HashSet<>(Set.of(almacenero)));
        usuarios.save(persona);
        tokenAlmacenero = login(persona.getEmail());
    }

    @Test
    @DisplayName("El Admin recibe los pasos de una tarea de administración, sin bloqueo")
    void adminRecibeLosPasos() throws Exception {
        preguntar(tokenAdmin, "¿Cómo creo un usuario?", "web")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motor").value("LOCAL"))
                .andExpect(jsonPath("$.temas[0].id").value("crear-usuario"))
                .andExpect(jsonPath("$.temas[0].ruta").value("/users"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist())
                .andExpect(jsonPath("$.respuesta", containsString("Nuevo usuario")));
    }

    @Test
    @DisplayName("Un rol propio con el permiso recibe la tarea; sin el permiso, el motivo es el permiso")
    void rolPropioSegunSusPermisos() throws Exception {
        preguntar(tokenAlmacenero, "¿Cómo registro una entrada?", "web")
                .andExpect(jsonPath("$.temas[0].id").value("registrar-movimiento"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
        preguntar(tokenAlmacenero, "¿Cómo registro un artículo nuevo?", "web")
                .andExpect(jsonPath("$.temas.length()").value(0))
                .andExpect(jsonPath("$.bloqueado.motivo").value("PERMISO"))
                .andExpect(jsonPath("$.respuesta", containsString("Roles y permisos")));
    }

    @Test
    @DisplayName("Una tarea del Admin le explica a un usuario que la hace el Admin")
    void tareaDelAdminParaUnUsuario() throws Exception {
        preguntar(tokenAlmacenero, "¿Cómo creo un usuario?", "web")
                .andExpect(jsonPath("$.bloqueado.motivo").value("NIVEL"))
                .andExpect(jsonPath("$.respuesta", containsString("Admin de tu empresa")));
    }

    @Test
    @DisplayName("Lo que el plan no incluye se explica con los planes que sí lo traen")
    void moduloFueraDelPlan() throws Exception {
        preguntar(tokenAdmin, "¿Cómo exporto un reporte a Excel?", "web")
                .andExpect(jsonPath("$.bloqueado.motivo").value("PLAN"))
                .andExpect(jsonPath("$.respuesta", containsString("Intermedio")))
                .andExpect(jsonPath("$.respuesta", containsString("Mejorar plan")));
    }

    @Test
    @DisplayName("Tras cambiar de plan, el asistente usa los módulos de hoy aunque el token sea anterior")
    void usaLosModulosVigentesDelPlan() throws Exception {
        PlanSuscripcion intermedio = planes.findByNombreIgnoreCase("INTERMEDIO").orElseThrow();
        mockMvc.perform(put("/api/saas/superadmin/tenants/{id}/suscripcion", empresa.getId())
                        .with(user("superadmin@nexomrp.com").roles("SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":%d,"periodicidad":"MENSUAL","fechaFin":"%s","motivo":"Prueba del asistente"}
                                """.formatted(intermedio.getId(), LocalDate.now().plusMonths(1))))
                .andExpect(status().isOk());

        preguntar(tokenAdmin, "¿Cómo ejecuto el MRP?", "web")
                .andExpect(jsonPath("$.temas[0].id").value("ejecutar-mrp"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
    }

    @Test
    @DisplayName("El Super Admin recibe sus tareas de plataforma sin un falso 'no tienes permiso'")
    void superAdminRecibeSusTareas() throws Exception {
        preguntarComoSuperAdmin("¿Cómo apruebo un pago?")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temas[0].id").value("sa-aprobar-pago"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
        preguntarComoSuperAdmin("¿Cómo veo la bitácora de una empresa?")
                .andExpect(jsonPath("$.temas[0].id").value("sa-bitacoras"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
        preguntarComoSuperAdmin("¿Cómo cambio el plan de una empresa?")
                .andExpect(jsonPath("$.temas[0].id").value("sa-ajustar-suscripcion"));
    }

    @Test
    @DisplayName("Al Super Admin una tarea de las empresas se le explica por su nivel")
    void superAdminYTareasDeEmpresa() throws Exception {
        preguntarComoSuperAdmin("¿Cómo registro una entrada de inventario?")
                .andExpect(jsonPath("$.bloqueado.motivo").value("NIVEL"))
                .andExpect(jsonPath("$.respuesta", containsString("Super Admin")));
    }

    @Test
    @DisplayName("El Admin que pregunta por su equipo recibe 'Crear un usuario', no la tarea del Super Admin")
    void adminYSuEquipo() throws Exception {
        for (String canal : List.of("web", "movil")) {
            preguntar(tokenAdmin, "¿Cómo creo un usuario para mi equipo?", canal)
                    .andExpect(jsonPath("$.temas[0].id").value("crear-usuario"))
                    .andExpect(jsonPath("$.bloqueado").doesNotExist());
        }
        preguntar(tokenAdmin, "¿Cómo cambio el plan de mi empresa?", "web")
                .andExpect(jsonPath("$.temas[0].id").value("mejorar-plan"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
        preguntarComoSuperAdmin("¿Cómo creo un usuario para mi equipo?")
                .andExpect(jsonPath("$.temas[0].id").value("sa-cuentas-plataforma"))
                .andExpect(jsonPath("$.bloqueado").doesNotExist());
    }

    @Test
    @DisplayName("Una palabra común no gana: '¿cómo cambio el logo?' no responde con la contraseña")
    void palabraComunNoGana() throws Exception {
        preguntar(tokenAlmacenero, "¿Cómo cambio el logo?", "web")
                .andExpect(jsonPath("$.temas.length()").value(0))
                .andExpect(jsonPath("$.bloqueado.motivo").value("PERMISO"))
                .andExpect(jsonPath("$.respuesta", containsString("Roles y permisos")));
        // La bitácora de la empresa la ve su Admin; no se le dice que es cosa del equipo de NexoMRP.
        preguntar(tokenAlmacenero, "¿Cómo veo la bitácora de una empresa?", "web")
                .andExpect(jsonPath("$.bloqueado.motivo").value("NIVEL"))
                .andExpect(jsonPath("$.respuesta", containsString("Admin de tu empresa")));
    }

    @Test
    @DisplayName("Un rol con el permiso de personalizar recibe la tarea también en el celular")
    void rolConPermisoDePersonalizar() throws Exception {
        Rol disenador = new Rol("DISENO_AYUDA_" + empresa.getId());
        disenador.setEmpresaId(empresa.getId());
        disenador.setPermisos(new HashSet<>(List.of(permiso("PERSONALIZACION", "EDITAR"))));
        disenador = roles.save(disenador);
        Usuario persona = new Usuario("Rosa", "Diseño", "diseno-" + empresa.getId() + "@ayuda.test",
                passwordEncoder.encode(CLAVE));
        persona.setEmpresaId(empresa.getId());
        persona.setRoles(new HashSet<>(Set.of(disenador)));
        usuarios.save(persona);
        String token = login(persona.getEmail());

        for (String canal : List.of("web", "movil")) {
            preguntar(token, "¿Cómo cambio los colores?", canal)
                    .andExpect(jsonPath("$.temas[0].id").value("personalizar"))
                    .andExpect(jsonPath("$.bloqueado").doesNotExist());
        }
    }

    @Test
    @DisplayName("En el celular responde con la pantalla de la app")
    void canalMovil() throws Exception {
        preguntar(tokenAlmacenero, "¿Cómo registro una entrada?", "movil")
                .andExpect(jsonPath("$.temas[0].pantalla").value("movimientos"));
    }

    @Test
    @DisplayName("El catálogo sugiere primero lo de la pantalla abierta y no muestra tareas ajenas")
    void catalogoSegunPantallaYRol() throws Exception {
        mockMvc.perform(get("/api/ayuda").param("canal", "web").param("ruta", "/inventario/saldos")
                        .header("Authorization", "Bearer " + tokenAlmacenero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sugerencias[0]").value("¿Cómo registro una entrada?"))
                .andExpect(jsonPath("$.temas[*].id", hasItem("saldos")))
                .andExpect(jsonPath("$.temas[*].id", not(hasItem("crear-usuario"))))
                .andExpect(jsonPath("$.conIa").value(false));
    }

    @Test
    @DisplayName("Valida la pregunta y exige sesión")
    void validaciones() throws Exception {
        preguntar(tokenAdmin, " ", "web").andExpect(status().isBadRequest());
        preguntar(tokenAdmin, "¿Cómo creo un usuario?", "fax").andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/ayuda/preguntar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"hola\"}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions preguntar(String token, String pregunta, String canal) throws Exception {
        return mockMvc.perform(post("/api/ayuda/preguntar").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"" + pregunta + "\",\"canal\":\"" + canal + "\"}"));
    }

    private ResultActions preguntarComoSuperAdmin(String pregunta) throws Exception {
        return mockMvc.perform(post("/api/ayuda/preguntar")
                .with(user("superadmin@nexomrp.com").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"" + pregunta + "\",\"canal\":\"web\"}"));
    }

    private Permiso permiso(String modulo, String accion) {
        return permisos.findByModuloAndAccion(modulo, accion).orElseThrow();
    }

    private String login(String email) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.accessToken");
    }
}
