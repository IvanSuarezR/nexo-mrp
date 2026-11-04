package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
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

import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.AjustePlataformaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.security.RolBaseService;

/**
 * Lo configurable de la plataforma desde la consola del Super Admin: altas y edición de empresas, sus
 * miembros, planes y módulos, ajustes de cobro y registro.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlataformaIntegrationTest {

    private static final AtomicLong SECUENCIA = new AtomicLong(9700);
    private static final String CLAVE = "12345678";
    private static final String BASE = "/api/saas/superadmin";

    @Autowired private MockMvc mockMvc;
    @Autowired private PlanSuscripcionRepository planes;
    @Autowired private SuscripcionEmpresaRepository suscripciones;
    @Autowired private AjustePlataformaRepository ajustes;
    @Autowired private RolBaseService rolesBase;

    @AfterEach
    void volverAlEstadoInicial() {
        ajustes.deleteAll();
    }

    @Test
    @DisplayName("El aviso y el registro abierto se leen sin iniciar sesión; los ajustes, no")
    void loPublicoDeLaPlataforma() throws Exception {
        mockMvc.perform(get("/api/saas/plataforma")).andExpect(status().isOk());
        mockMvc.perform(get(BASE + "/ajustes")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Crea una empresa con su Admin sin pago: entra, y los datos se pueden corregir")
    void altaYEdicionDeEmpresa() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        long intermedio = planes.findByNombreIgnoreCase("INTERMEDIO").orElseThrow().getId();
        String creada = mockMvc.perform(comoSuperAdmin(post(BASE + "/empresas")).contentType(MediaType.APPLICATION_JSON)
                        .content(empresa(n, intermedio, "admin-" + n + "@alta.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resumen.razonSocial").value("Ladrillera " + n))
                .andExpect(jsonPath("$.resumen.estadoSuscripcion").value("ACTIVA"))
                .andExpect(jsonPath("$.suscripcion.plan").value("INTERMEDIO"))
                .andExpect(jsonPath("$.historial[0].accion").value("ALTA_PLATAFORMA"))
                .andReturn().getResponse().getContentAsString();
        int idEmpresa = JsonPath.read(creada, "$.resumen.idEmpresa");

        // El Admin entra con la contraseña inicial, aunque sea simple.
        String token = token("admin-" + n + "@alta.test", CLAVE);
        mockMvc.perform(get("/api/saas/mi-suscripcion").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("INTERMEDIO"));
        mockMvc.perform(comoAdmin(post(BASE + "/empresas")).contentType(MediaType.APPLICATION_JSON)
                        .content(empresa(n + 1, intermedio, "otro@alta.test")))
                .andExpect(status().isForbidden());

        // El mismo NIT no se repite.
        mockMvc.perform(comoSuperAdmin(post(BASE + "/empresas")).contentType(MediaType.APPLICATION_JSON)
                        .content(empresa(n, intermedio, "distinto-" + n + "@alta.test")))
                .andExpect(status().isConflict());

        mockMvc.perform(comoSuperAdmin(put(BASE + "/empresas/{id}", idEmpresa)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"razonSocial":"Ladrillera Sur","nit":"NIT-ALTA-%d","ciudad":"Tarija",
                                 "correoContacto":"ventas@ladrillera.test","telefono":"+591 4 6641234"}
                                """.formatted(n)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.razonSocial").value("Ladrillera Sur"))
                .andExpect(jsonPath("$.resumen.ciudad").value("Tarija"));
    }

    @Test
    @DisplayName("Crea y edita miembros de una empresa: roles de esa empresa y dentro del límite del plan")
    void miembrosDeUnaEmpresa() throws Exception {
        rolesBase.asegurarRolesBase();
        long n = SECUENCIA.incrementAndGet();
        long gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow().getId();
        String creada = mockMvc.perform(comoSuperAdmin(post(BASE + "/empresas")).contentType(MediaType.APPLICATION_JSON)
                        .content(empresa(n, gratis, "admin-" + n + "@miembros.test")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.suscripcion.fechaFin").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        int idEmpresa = JsonPath.read(creada, "$.resumen.idEmpresa");
        String rutaMiembros = BASE + "/tenants/" + idEmpresa + "/miembros";

        String roles = mockMvc.perform(comoSuperAdmin(get(BASE + "/tenants/{id}/roles", idEmpresa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre", hasItem("ALMACENERO")))
                .andExpect(jsonPath("$[*].nombre", not(hasItem("SUPER_ADMIN"))))
                .andReturn().getResponse().getContentAsString();
        List<Integer> almacenero = JsonPath.read(roles, "$[?(@.nombre == 'ALMACENERO')].id");
        List<Integer> planificador = JsonPath.read(roles, "$[?(@.nombre == 'PLANIFICADOR')].id");

        String creado = mockMvc.perform(comoSuperAdmin(post(rutaMiembros)).contentType(MediaType.APPLICATION_JSON)
                        .content(miembro("uno-" + n + "@miembros.test", almacenero.getFirst())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("ALMACENERO"))
                .andReturn().getResponse().getContentAsString();
        int idUsuario = JsonPath.read(creado, "$.id");
        assertThat(token("uno-" + n + "@miembros.test", CLAVE)).isNotBlank();

        mockMvc.perform(comoSuperAdmin(put(rutaMiembros + "/{u}", idUsuario)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Rosa","apellido":"Vaca","email":"rosa-%d@miembros.test","rolIds":[%d]}
                                """.formatted(n, planificador.getFirst())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rosa"))
                .andExpect(jsonPath("$.roles[0]").value("PLANIFICADOR"));

        // Sin roles, o con el de Super Admin, no se guarda.
        mockMvc.perform(comoSuperAdmin(post(rutaMiembros)).contentType(MediaType.APPLICATION_JSON)
                        .content(miembro("sinrol-" + n + "@miembros.test", null)))
                .andExpect(status().isBadRequest());

        // Gratis admite 3 usuarios: el Admin, el primero y uno más.
        mockMvc.perform(comoSuperAdmin(post(rutaMiembros)).contentType(MediaType.APPLICATION_JSON)
                        .content(miembro("dos-" + n + "@miembros.test", almacenero.getFirst())))
                .andExpect(status().isCreated());
        mockMvc.perform(comoSuperAdmin(post(rutaMiembros)).contentType(MediaType.APPLICATION_JSON)
                        .content(miembro("tres-" + n + "@miembros.test", almacenero.getFirst())))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Los planes se editan: los módulos valen de inmediato, se crean y se retiran del catálogo")
    void planes() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        mockMvc.perform(comoSuperAdmin(get(BASE + "/planes")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].modulos[*]", hasItem("MOTOR_MRP")));
        mockMvc.perform(comoSuperAdmin(get(BASE + "/planes/modulos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo", hasItem("REPORTES_IA")));
        mockMvc.perform(comoAdmin(get(BASE + "/planes"))).andExpect(status().isForbidden());

        // Un plan nuevo aparece en el catálogo público; retirado, ya no.
        String nombre = "CORPORATIVO" + n;
        String cuerpo = plan(nombre, "199.00", true, "\"CATALOGO\",\"INVENTARIOS\"");
        String creado = mockMvc.perform(comoSuperAdmin(post(BASE + "/planes")).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.empresas").value(0))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(creado, "$.id");
        mockMvc.perform(get("/api/saas/planes"))
                .andExpect(jsonPath("$[*].nombre", hasItem(nombre)));
        mockMvc.perform(comoSuperAdmin(post(BASE + "/planes")).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isConflict());
        mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                        .content(plan(nombre, "199.00", false, "\"CATALOGO\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        mockMvc.perform(get("/api/saas/planes"))
                .andExpect(jsonPath("$[*].nombre", not(hasItem(nombre))));
        // Tampoco se contrata llamando a la API directamente.
        mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(registro(n, id, "", "")))
                .andExpect(status().isBadRequest());

        // Lo que no funcionaría no se guarda.
        mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                        .content(plan(nombre, "199.00", false, "\"CATALOGO\",\"MOTOR_MRP\"")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                        .content(plan(nombre, "199.00", false, "\"INVENTARIOS\"")))
                .andExpect(status().isBadRequest());
        PlanSuscripcion gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow();
        mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", gratis.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(plan("GRATIS", "0", false, "\"CATALOGO\"")))
                .andExpect(status().isConflict());
        mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", gratis.getId())).contentType(MediaType.APPLICATION_JSON)
                        .content(plan("GRATIS", "10", true, "\"CATALOGO\"")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Un cambio de módulos llega a la empresa sin volver a entrar")
    void losModulosValenDeInmediato() throws Exception {
        long n = SECUENCIA.incrementAndGet();
        PlanSuscripcion plan = planes.findByNombreIgnoreCase("BASICO").orElseThrow();
        String creada = mockMvc.perform(comoSuperAdmin(post(BASE + "/empresas")).contentType(MediaType.APPLICATION_JSON)
                        .content(empresa(n, plan.getId(), "admin-" + n + "@modulos.test")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat((Integer) JsonPath.read(creada, "$.resumen.idEmpresa")).isPositive();
        String token = token("admin-" + n + "@modulos.test", CLAVE);
        mockMvc.perform(get("/api/proveedores").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        List<String> modulos = plan.getModulos().stream().filter(m -> !"PROVEEDORES".equals(m)).toList();
        String lista = "\"" + String.join("\",\"", modulos) + "\"";
        try {
            mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", plan.getId()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(plan("BASICO", "19.00", true, lista)))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/proveedores").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.moduloRequerido").value("PROVEEDORES"));
        } finally {
            mockMvc.perform(comoSuperAdmin(put(BASE + "/planes/{id}", plan.getId()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(plan("BASICO", "19.00", true, lista + ",\"PROVEEDORES\"")))
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Ajustes: datos de cobro, registro abierto o cerrado y aviso para todos")
    void ajustesDeLaPlataforma() throws Exception {
        mockMvc.perform(comoSuperAdmin(get(BASE + "/ajustes")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ajustes.registroAbierto").value(true))
                .andExpect(jsonPath("$.servicios[*].nombre", hasItem("Asistente de reportes con IA")));
        mockMvc.perform(comoAdmin(get(BASE + "/ajustes"))).andExpect(status().isForbidden());

        guardarAjustes(false, false, "Mantenimiento el domingo a las 6:00");
        mockMvc.perform(get("/api/saas/plataforma"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avisoTexto").value("Mantenimiento el domingo a las 6:00"))
                .andExpect(jsonPath("$.registroAbierto").value(false));

        long basico = planes.findByNombreIgnoreCase("BASICO").orElseThrow().getId();
        mockMvc.perform(get("/api/saas/pagos/info-qr").param("planId", String.valueOf(basico)).param("periodo", "MENSUAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banco").value("Banco de Prueba"))
                .andExpect(jsonPath("$.numeroCuenta").value("123-456"));

        long n = SECUENCIA.incrementAndGet();
        mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(registro(n, planes.findByNombreIgnoreCase("GRATIS").orElseThrow().getId(), "", "")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Con la aprobación automática, un comprobante activa la suscripción y queda en Pagos para revisar")
    void comprobanteAprobadoAutomaticamente() throws Exception {
        guardarAjustes(true, true, "");
        long n = SECUENCIA.incrementAndGet();
        long basico = planes.findByNombreIgnoreCase("BASICO").orElseThrow().getId();
        String referencia = "COMP" + n + "AUTO";
        mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(registro(n, basico, "\"metodoPago\":\"QR\",\"comprobantePago\":\"" + referencia + "\",", "")))
                .andExpect(status().isCreated());

        var suscripcion = suscripciones.findAll().stream()
                .filter(s -> referencia.equals(s.getReferenciaPago())).findFirst().orElseThrow();
        assertThat(suscripcion.getEstado()).isEqualTo("ACTIVA");
        assertThat(suscripcion.getEstadoPago()).isEqualTo("PAGADO");

        mockMvc.perform(comoSuperAdmin(get(BASE + "/pagos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accion").value("PAGO_COMPROBANTE"))
                .andExpect(jsonPath("$[0].empresa").value("Registro " + n));
    }

    @Test
    @DisplayName("Sin la aprobación automática, un comprobante espera la revisión del Super Admin")
    void comprobanteSinAprobacionAutomatica() throws Exception {
        guardarAjustes(false, true, "");
        long n = SECUENCIA.incrementAndGet();
        long basico = planes.findByNombreIgnoreCase("BASICO").orElseThrow().getId();
        String referencia = "COMP" + n + "MANUAL";
        mockMvc.perform(post("/api/saas/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(registro(n, basico, "\"metodoPago\":\"QR\",\"comprobantePago\":\"" + referencia + "\",", "")))
                .andExpect(status().isCreated());
        var suscripcion = suscripciones.findAll().stream()
                .filter(s -> referencia.equals(s.getReferenciaPago())).findFirst().orElseThrow();
        assertThat(suscripcion.getEstado()).isEqualTo("PENDIENTE_VERIFICACION");
    }

    private void guardarAjustes(boolean aprobar, boolean abierto, String aviso) throws Exception {
        mockMvc.perform(comoSuperAdmin(put(BASE + "/ajustes")).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"banco":"Banco de Prueba","cuenta":"123-456","titular":"Nexo","aprobarComprobantes":%b,
                                 "registroAbierto":%b,"avisoTexto":"%s","avisoTipo":"INFO","correoSoporte":"soporte@nexo.test"}
                                """.formatted(aprobar, abierto, aviso)))
                .andExpect(status().isOk());
    }

    private String token(String email, String clave) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + clave + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.accessToken");
    }

    private static String empresa(long n, long plan, String correo) {
        return """
                {"nit":"NIT-ALTA-%d","razonSocial":"Ladrillera %d","ciudad":"Sucre","planId":%d,"periodicidad":"MENSUAL",
                 "adminNombre":"Ana","adminApellido":"Paz","adminEmail":"%s","adminPassword":"%s","motivo":"Cliente en persona"}
                """.formatted(n, n, plan, correo, CLAVE);
    }

    private static String miembro(String correo, Integer rol) {
        return """
                {"nombre":"Luis","apellido":"Roca","email":"%s","password":"%s","passwordConfirmation":"%s","rolIds":[%s]}
                """.formatted(correo, CLAVE, CLAVE, rol == null ? "" : rol);
    }

    private static String plan(String nombre, String precio, boolean activo, String modulos) {
        return """
                {"nombre":"%s","descripcion":"Plan de prueba","maxUsuarios":15,"maxAlmacenes":5,"maxArticulos":2000,
                 "precioMensual":%s,"precioAnual":0,"backupsAutomaticos":true,"activo":%b,"modulos":[%s]}
                """.formatted(nombre, precio, activo, modulos);
    }

    private static String registro(long n, long plan, String pago, String extra) {
        return """
                {"nit":"NIT-REG-%d","razonSocial":"Registro %d","planId":%d,%s%s
                 "adminNombre":"Eva","adminApellido":"Soto","adminEmail":"eva-%d@registro.test","adminPassword":"%s"}
                """.formatted(n, n, plan, pago, extra, n, CLAVE);
    }

    private static MockHttpServletRequestBuilder comoSuperAdmin(MockHttpServletRequestBuilder peticion) {
        return peticion.with(user("plataforma@nexomrp.test").roles("SUPER_ADMIN"));
    }

    private static MockHttpServletRequestBuilder comoAdmin(MockHttpServletRequestBuilder peticion) {
        return peticion.with(user("admin@empresa.test").roles("ADMINISTRADOR"));
    }
}
