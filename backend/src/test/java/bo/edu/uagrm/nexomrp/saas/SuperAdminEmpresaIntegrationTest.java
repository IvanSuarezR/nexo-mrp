package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.auth.PasswordRecoveryTokenRepository;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/**
 * Consola del Super Admin sobre cada empresa: ficha, miembros, ajuste de la suscripción y recuperación
 * del acceso de un Admin sin correo configurado.
 */
@SpringBootTest(properties = "app.password-recovery.mail-enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SuperAdminEmpresaIntegrationTest {

    private static final AtomicLong SECUENCIA = new AtomicLong(9300);
    private static final String CLAVE = "Password123!";

    @Autowired private MockMvc mockMvc;
    @Autowired private PlanSuscripcionRepository planes;
    @Autowired private EmpresaRepository empresas;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PasswordRecoveryTokenRepository enlacesRecuperacion;

    private Empresa empresa;
    private String adminEmail;
    private String tokenAdmin;

    @BeforeEach
    void registrarEmpresa() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        adminEmail = "admin-" + n + "@consola.test";
        PlanSuscripcion gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow();
        String cuerpo = mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nit":"NIT-CONSOLA-%d","razonSocial":"Metalurgica %d","planId":%d,
                                 "adminNombre":"Carla","adminApellido":"Rojas","adminEmail":"%s","adminPassword":"%s",
                                 "ciudad":"Santa Cruz"}
                                """.formatted(n, n, gratis.getId(), adminEmail, CLAVE)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        tokenAdmin = JsonPath.read(cuerpo, "$.accessToken");
        empresa = empresas.findByNit("NIT-CONSOLA-" + n).orElseThrow();
    }

    @AfterEach
    void borrarEnlacesDeRecuperacion() {
        // La base en memoria es la misma para todos los contextos: un enlace que quede impide a otras pruebas borrar usuarios.
        enlacesRecuperacion.deleteAll();
    }

    @Test
    @DisplayName("La ficha muestra la cuenta, el plan, el consumo frente a los límites y los módulos")
    void fichaDeLaEmpresa() throws Exception {
        mockMvc.perform(comoSuperAdmin(get("/api/saas/superadmin/tenants/{id}", empresa.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.razonSocial").value(empresa.getRazonSocial()))
                .andExpect(jsonPath("$.resumen.adminEmail").value(adminEmail))
                .andExpect(jsonPath("$.suscripcion.plan").value("GRATIS"))
                .andExpect(jsonPath("$.uso[0].recurso").value("USUARIOS"))
                .andExpect(jsonPath("$.uso[0].usados").value(1))
                .andExpect(jsonPath("$.uso[0].limite").value(3))
                .andExpect(jsonPath("$.modulos", hasItem("INVENTARIOS")));
        mockMvc.perform(comoSuperAdmin(get("/api/saas/superadmin/tenants/{id}", 987654L)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Lista los miembros y puede desactivar y reactivar una cuenta con su motivo")
    void miembrosYEstadoDeUnaCuenta() throws Exception {
        Usuario admin = usuarios.findByEmailIgnoreCase(adminEmail).orElseThrow();
        mockMvc.perform(comoSuperAdmin(get("/api/saas/superadmin/tenants/{id}/miembros", empresa.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value(adminEmail))
                .andExpect(jsonPath("$[0].nivel").value("ADMIN"));

        mockMvc.perform(comoSuperAdmin(patch("/api/saas/superadmin/tenants/{id}/miembros/{u}/estado",
                        empresa.getId(), admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false,\"motivo\":\"Acceso indebido reportado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        login(adminEmail, CLAVE).andExpect(status().isUnauthorized());

        mockMvc.perform(comoSuperAdmin(patch("/api/saas/superadmin/tenants/{id}/miembros/{u}/estado",
                        empresa.getId(), admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":true,\"motivo\":\"Revisado\"}"))
                .andExpect(status().isOk());
        login(adminEmail, CLAVE).andExpect(status().isOk());

        // Sin motivo no hay cambio, y una cuenta de otra empresa no se toca desde esta ficha.
        mockMvc.perform(comoSuperAdmin(patch("/api/saas/superadmin/tenants/{id}/miembros/{u}/estado",
                        empresa.getId(), admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false,\"motivo\":\" \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(comoSuperAdmin(patch("/api/saas/superadmin/tenants/{id}/miembros/{u}/estado",
                        empresa.getId() + 1000, admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false,\"motivo\":\"Otra empresa\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Ajusta plan y vigencia sin pago, lo deja en el historial y la empresa ve los módulos nuevos")
    void ajustaLaSuscripcion() throws Exception {
        PlanSuscripcion intermedio = planes.findByNombreIgnoreCase("INTERMEDIO").orElseThrow();
        LocalDate vence = LocalDate.now().plusMonths(3);
        mockMvc.perform(comoSuperAdmin(put("/api/saas/superadmin/tenants/{id}/suscripcion", empresa.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":%d,"periodicidad":"ANUAL","fechaFin":"%s","motivo":"Cortesía por la feria"}
                                """.formatted(intermedio.getId(), vence)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suscripcion.plan").value("INTERMEDIO"))
                .andExpect(jsonPath("$.suscripcion.periodicidad").value("ANUAL"))
                .andExpect(jsonPath("$.suscripcion.fechaFin").value(vence.toString()))
                .andExpect(jsonPath("$.historial[0].accion").value("AJUSTE_SUPER_ADMIN"))
                .andExpect(jsonPath("$.historial[0].motivo", org.hamcrest.Matchers.containsString("Cortesía")));

        mockMvc.perform(get("/api/saas/mis-modulos").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(jsonPath("$", hasItem("MOTOR_MRP")));

        mockMvc.perform(comoSuperAdmin(put("/api/saas/superadmin/tenants/{id}/suscripcion", empresa.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planId":%d,"periodicidad":"MENSUAL","fechaFin":"%s","motivo":"Fecha pasada"}
                                """.formatted(intermedio.getId(), LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Genera un enlace de recuperación que funciona una vez, aunque no haya correo")
    void enlaceDeRecuperacionParaElAdmin() throws Exception {
        Usuario admin = usuarios.findByEmailIgnoreCase(adminEmail).orElseThrow();
        String cuerpo = mockMvc.perform(comoSuperAdmin(post(
                        "/api/saas/superadmin/tenants/{id}/miembros/{u}/enlace-recuperacion",
                        empresa.getId(), admin.getId()))
                        .header("Origin", "http://localhost:4200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enlace", startsWith("http://localhost:4200/recuperar-password#token=")))
                .andReturn().getResponse().getContentAsString();
        String enlace = JsonPath.read(cuerpo, "$.enlace");
        String token = URLDecoder.decode(enlace.substring(enlace.indexOf("#token=") + 7), StandardCharsets.UTF_8);

        mockMvc.perform(post("/api/auth/confirmar-recuperacion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"nuevaPassword\":\"OtraClave456!\"}"))
                .andExpect(status().isOk());
        login(adminEmail, "OtraClave456!").andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/confirmar-recuperacion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\",\"nuevaPassword\":\"Tercera789!\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("El Admin de una empresa no usa la consola de la plataforma")
    void soloElSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/saas/superadmin/tenants/{id}", empresa.getId())
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/saas/superadmin/tenants/{id}/miembros", empresa.getId())
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El Admin genera un enlace de recuperación para una cuenta de su empresa")
    void adminGeneraEnlaceParaSuEmpresa() throws Exception {
        Usuario admin = usuarios.findByEmailIgnoreCase(adminEmail).orElseThrow();
        String cuerpo = mockMvc.perform(post("/api/users/{id}/enlace-recuperacion", admin.getId())
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .header("Origin", "http://localhost:4200"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<String>read(cuerpo, "$.enlace")).contains("/recuperar-password#token=");

        mockMvc.perform(get("/api/auth/recuperacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.correoHabilitado").value(false));
    }

    private MockHttpServletRequestBuilder comoSuperAdmin(MockHttpServletRequestBuilder peticion) {
        return peticion.with(user("superadmin@nexomrp.com").roles("SUPER_ADMIN"));
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String clave) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + clave + "\"}"));
    }
}
