package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PagoAuditoria;
import bo.edu.uagrm.nexomrp.saas.model.SolicitudUpgrade;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PagoAuditoriaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SolicitudUpgradeRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.service.SaasDataInitializer;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.CalendarioFabricaRepository;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SaasIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(100);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private PlanSuscripcionRepository planSuscripcionRepository;

    @Autowired
    private SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    @Autowired
    private SolicitudUpgradeRepository solicitudUpgradeRepository;

    @Autowired
    private PagoAuditoriaRepository pagoAuditoriaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private bo.edu.uagrm.nexomrp.security.RolBaseService rolBaseService;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private ParametroSistemaRepository parametroSistemaRepository;

    @Autowired
    private CalendarioFabricaRepository calendarioFabricaRepository;

    @Autowired
    private SaasDataInitializer saasDataInitializer;

    private Long idPlanGratis;
    private Long idPlanBasico;
    private Long idPlanEnterprise;

    @BeforeEach
    void setUp() {
        saasDataInitializer.run(null);

        Rol rolAdmin = rolRepository.findWithPermisosByNombre("ADMINISTRADOR").orElseGet(() -> {
            Rol r = new Rol("ADMINISTRADOR");
            return rolRepository.save(r);
        });

        Permiso pAlmCrear = permisoRepository.findByModuloAndAccion("ALMACENES", "CREAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("ALMACENES", "CREAR")));
        Permiso pAlmConsultar = permisoRepository.findByModuloAndAccion("ALMACENES", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("ALMACENES", "CONSULTAR")));
        Permiso pArtConsultar = permisoRepository.findByModuloAndAccion("ARTICULOS", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR")));
        Permiso pMrpEjecutar = permisoRepository.findByModuloAndAccion("MRP", "EJECUTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("MRP", "EJECUTAR")));

        rolAdmin.getPermisos().add(pAlmCrear);
        rolAdmin.getPermisos().add(pAlmConsultar);
        rolAdmin.getPermisos().add(pArtConsultar);
        rolAdmin.getPermisos().add(pMrpEjecutar);
        rolRepository.save(rolAdmin);

        idPlanGratis = planSuscripcionRepository.findByNombreIgnoreCase("GRATIS")
                .orElseThrow().getId();
        idPlanBasico = planSuscripcionRepository.findByNombreIgnoreCase("BASICO")
                .orElseThrow().getId();
        idPlanEnterprise = planSuscripcionRepository.findByNombreIgnoreCase("AVANZADO")
                .orElseThrow().getId();
    }

    @Test
    @DisplayName("GET /api/saas/planes es público y retorna los 4 planes estándar")
    void obtenerPlanes_publico_retornaPlanes() throws Exception {
        mockMvc.perform(get("/api/saas/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].precioMensual").value(0.00))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].precioMensual").value(19.00))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].precioAnual").value(182.40))
                .andExpect(jsonPath("$[?(@.nombre == 'INTERMEDIO')].precioMensual").value(49.00))
                .andExpect(jsonPath("$[?(@.nombre == 'AVANZADO')].precioMensual").value(99.00));
    }

    @Test
    @DisplayName("Los beneficios de cada plan salen de sus límites y módulos reales")
    void obtenerPlanes_beneficiosSegunLimitesYModulos() throws Exception {
        mockMvc.perform(get("/api/saas/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].maxUsuarios").value(5))
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].caracteristicas[*]", hasItem("Hasta 5 usuarios")))
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].caracteristicas[*]", hasItem("14 días de prueba, sin tarjeta")))
                .andExpect(jsonPath("$[?(@.nombre == 'GRATIS')].caracteristicas[*]",
                        not(hasItem("Cálculo MRP con políticas de lote, excepciones y pegging"))))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].caracteristicas[*]", hasItem("Hasta 2.000 artículos")))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].caracteristicas[*]",
                        hasItem("Respaldos manuales y automáticos, con restauración por módulo")))
                .andExpect(jsonPath("$[?(@.nombre == 'INTERMEDIO')].caracteristicas[*]",
                        hasItem("Cálculo MRP con políticas de lote, excepciones y pegging")))
                .andExpect(jsonPath("$[?(@.nombre == 'AVANZADO')].caracteristicas[*]", hasItem("Usuarios ilimitados")))
                .andExpect(jsonPath("$[?(@.nombre == 'AVANZADO')].caracteristicas[*]",
                        hasItem("Consultas de reportes en lenguaje natural y por voz")));
    }

    @Test
    @DisplayName("Registro exitoso crea empresa, suscripción, admin y seed obligatorio devolviendo JWT")
    void registroFeliz_creaEmpresaUsuarioYSuscripcion_yDevuelveToken() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-" + seq;
        String email = "admin-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Industrias Metalicas del Norte S.R.L.",
              "codigoEmpresa": "EMP-%d",
              "dominioSlug": "metalicas-norte-%d",
              "tipoRubro": "MANUFACTURA",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-PAY-OK-01",
              "adminNombre": "Carlos",
              "adminApellido": "Montaño",
              "adminEmail": "%s",
              "adminPassword": "Password123!",
              "adminTelefono": "77889900",
              "correoEmpresa": "Ventas@Metalicas-Norte.example.com",
              "telefonoEmpresa": "+591 3 3456789",
              "ciudad": "Santa Cruz"
            }
            """, nit, seq, seq, idPlanBasico, email);

        MvcResult result = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.roles[0]").value("ADMINISTRADOR"))
                .andReturn();

        // Verificar persistencia de Empresa
        Optional<Empresa> empOpt = empresaRepository.findByNit(nit);
        assertThat(empOpt).isPresent();
        Empresa empresa = empOpt.get();
        assertThat(empresa.getRazonSocial()).isEqualTo("Industrias Metalicas del Norte S.R.L.");
        assertThat(empresa.getCorreoContacto()).isEqualTo("ventas@metalicas-norte.example.com");
        assertThat(empresa.getTelefono()).isEqualTo("+591 3 3456789");
        assertThat(empresa.getCiudad()).isEqualTo("Santa Cruz");

        // Verificar Suscripción pendiente de verificación del pago QR
        Optional<SuscripcionEmpresa> suscOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId());
        assertThat(suscOpt).isPresent();
        assertThat(suscOpt.get().getEstado()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(suscOpt.get().getPlan().getNombre()).isEqualTo("BASICO");
        assertThat(suscOpt.get().getMontoPagado()).isEqualByComparingTo(new BigDecimal("19.00"));

        // Verificar Seed de ParametroSistema y CalendarioFabrica
        TenantContext.set(empresa.getId(), false);
        try {
            assertThat(parametroSistemaRepository.count()).isEqualTo(1);
            assertThat(calendarioFabricaRepository.count()).isGreaterThan(200);
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    @DisplayName("Registro con NIT duplicado devuelve 409 Conflict")
    void registro_nitDuplicado_devuelve409Conflict() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-" + seq;
        String email1 = "admin-dupnit-1-" + seq + "@example.com";
        String email2 = "admin-dupnit-2-" + seq + "@example.com";

        String json1 = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Fabrica Textil Uno",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-QR-01",
              "adminNombre": "Ana",
              "adminApellido": "Rojas",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanBasico, email1);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json1))
                .andExpect(status().isCreated());

        String json2 = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Fabrica Textil Dos",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-QR-02",
              "adminNombre": "Ana",
              "adminApellido": "Rojas",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanBasico, email2);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json2))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Registro con Email duplicado devuelve 409 Conflict")
    void registro_emailDuplicado_devuelve409Conflict() throws Exception {
        long seq = SEQ.incrementAndGet();
        String email = "admin-dupemail-" + seq + "@example.com";
        String nit1 = "NIT-E1-" + seq;
        String nit2 = "NIT-E2-" + seq;

        String json1 = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Fabrica Uno",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-QR-03",
              "adminNombre": "Pedro",
              "adminApellido": "Gomez",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit1, idPlanBasico, email);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json1))
                .andExpect(status().isCreated());

        String json2 = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Fabrica Dos",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-QR-04",
              "adminNombre": "Pedro",
              "adminApellido": "Gomez",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit2, idPlanBasico, email);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json2))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Registro con pago rechazado devuelve 400 y no persiste nada")
    void registro_pagoRechazado_devuelve400_rollbackTotal() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-RECHAZO-" + seq;
        String email = "rechazado-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Que Falla Pago",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "RECHAZAR",
              "adminNombre": "Elena",
              "adminApellido": "Vega",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanBasico, email);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Pago rechazado")));

        assertThat(empresaRepository.findByNit(nit)).isEmpty();
        assertThat(usuarioRepository.findByEmailIgnoreCase(email)).isEmpty();
    }

    @Test
    @DisplayName("Límite de plan excedido arroja 403 con código LIMITE_PLAN_EXCEDIDO")
    void limiteExcedido_bloqueaAltaCon403ProblemDetail() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-LIMITE-" + seq;
        String email = "mario-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Cuota Limitada",
              "planId": %d,
              "metodoPago": "TRANSFERENCIA",
              "referenciaPago": "REF-TRF-01",
              "adminNombre": "Mario",
              "adminApellido": "Bros",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanGratis, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");

        // Crear los 2 almacenes permitidos (límite en GRATIS)
        for (int i = 1; i <= 2; i++) {
            mockMvc.perform(post("/api/almacenes")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nombre\":\"Almacen Permitido " + i + "-" + seq + "\"}"))
                    .andExpect(status().isCreated());
        }

        // Intentar crear el 3er almacén (debe ser bloqueado por límite de plan)
        mockMvc.perform(post("/api/almacenes")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Almacen Excedido " + seq + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("LIMITE_PLAN_EXCEDIDO"))
                .andExpect(jsonPath("$.recurso").value("almacenes"))
                .andExpect(jsonPath("$.limite").value(2));
    }

    @Test
    @DisplayName("Suscripción inactiva o vencida bloquea endpoints operativos con 402 Payment Required")
    void suscripcionVencida_devuelve402PaymentRequired() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-VENC-" + seq;
        String email = "rosa-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Vencida S.A.",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-VENC-01",
              "adminNombre": "Rosa",
              "adminApellido": "Melgar",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanBasico, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();

        // Modificar suscripción para que quede VENCIDA
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        suscripcion.setFechaFin(LocalDate.now().minusDays(5));
        suscripcion.setEstado("VENCIDA");
        suscripcionEmpresaRepository.save(suscripcion);

        // Intentar consultar almacenes con la suscripción vencida
        mockMvc.perform(get("/api/almacenes")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_INACTIVA"));
    }

    @Test
    @DisplayName("Registro con correo o teléfonos inválidos devuelve 400 sin crear la empresa")
    void registro_contactoCorporativoInvalido_devuelve400() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-CONTACTO-" + seq;
        for (String contacto : new String[] {
                "\"correoEmpresa\": \"no-es-un-correo\"", "\"telefonoEmpresa\": \"llamar al gerente\"",
                "\"adminTelefono\": \"" + "7".repeat(31) + "\""}) {
            mockMvc.perform(post("/api/saas/registro")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(String.format("""
                        {
                          "nit": "%s",
                          "razonSocial": "Contacto inválido",
                          "planId": %d,
                          "adminNombre": "Admin",
                          "adminApellido": "Contacto",
                          "adminEmail": "contacto-%d@example.com",
                          "adminPassword": "Password123!",
                          %s
                        }
                        """, nit, idPlanGratis, seq, contacto)))
                    .andExpect(status().isBadRequest());
        }
        assertThat(empresaRepository.findByNit(nit)).isEmpty();
    }

    @Test
    @DisplayName("SUPER_ADMIN audita tenants y suspender el plan GRATIS bloquea la operación")
    void superAdmin_listaYcambiaEstadoTenant_suspendePlanGratis() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-SUPER-" + seq;
        String email = "super-tenant-" + seq + "@example.com";
        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa bajo auditoría",
              "planId": %d,
              "adminNombre": "Admin",
              "adminApellido": "Tenant",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanGratis, email);

        MvcResult registro = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();

        mockMvc.perform(get("/api/saas/superadmin/tenants")
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.idEmpresa == " + empresa.getId() + ")].totalUsuarios").value(1))
                .andExpect(jsonPath("$[?(@.idEmpresa == " + empresa.getId() + ")].planActual").value("GRATIS"))
                // Sin contacto corporativo en la solicitud, se usa el correo del administrador.
                .andExpect(jsonPath("$[?(@.idEmpresa == " + empresa.getId() + ")].correoContacto").value(email));

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/estado", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"nuevoEstado":"SUSPENDIDA","motivo":"Verificación de integración"}
                    """))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId())
                .orElseThrow();
        assertThat(suscripcion.getEstado()).isEqualTo("SUSPENDIDA");
        assertThat(suscripcion.getFechaFin()).isEqualTo(LocalDate.now().plusDays(14));

        mockMvc.perform(get("/api/almacenes")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_INACTIVA"));
    }

    @Test
    @DisplayName("Empresa nueva con 0 artículos ejecuta MRP sin fallar por configuración")
    void empresaNueva_con0Articulos_mrpEjecutable() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-MRP-" + seq;
        String email = "luis-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Nueva MRP S.A.",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-MRP-01",
              "adminNombre": "Luis",
              "adminApellido": "Camacho",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanEnterprise, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId())
                .orElseThrow();
        suscripcion.setEstado("ACTIVA");
        suscripcion.setEstadoPago("PAGADO");
        suscripcionEmpresaRepository.save(suscripcion);

        // Ejecutar corrida MRP con 0 artículos
        mockMvc.perform(post("/api/mrp/ejecutar")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.totalOrdenesGeneradas").value(0));
    }

    @Test
    @DisplayName("GET /api/saas/mi-suscripcion devuelve consumos, límites y días restantes")
    void miSuscripcion_devuelveConsumosYDiasRestantes() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-MON-" + seq;
        String email = "hugo-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Monitoreo S.A.",
              "planId": %d,
              "metodoPago": "QR",
              "referenciaPago": "REF-MON-01",
              "adminNombre": "Hugo",
              "adminApellido": "Banzer",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanBasico, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/saas/mi-suscripcion")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("BASICO"))
                .andExpect(jsonPath("$.estado").value("PENDIENTE_VERIFICACION"))
                .andExpect(jsonPath("$.diasRestantes").isNumber())
                .andExpect(jsonPath("$.usuarios.usados").value(1))
                .andExpect(jsonPath("$.usuarios.limite").value(15))
                .andExpect(jsonPath("$.usuarios.ilimitado").value(false))
                .andExpect(jsonPath("$.almacenes.usados").value(0))
                .andExpect(jsonPath("$.almacenes.limite").value(5));
    }

    @Test
    @DisplayName("Registro en Plan GRATIS crea suscripción permanente con fecha_fin nula y $0")
    void registroGratis_creaEmpresaYSuscripcionPermanenteSinFechaFin() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-FREE-" + seq;
        String email = "free-" + seq + "@example.com";

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa Gratuita Permanente",
              "planId": %d,
              "metodoPago": "GRATIS_PERMANENTE",
              "referenciaPago": "FREE-NO-CARD",
              "adminNombre": "Elena",
              "adminApellido": "Paz",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanGratis, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();

        SuscripcionEmpresa susc = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(susc.getPlan().getNombre()).isEqualTo("GRATIS");
        assertThat(susc.getEstado()).isEqualTo("ACTIVA");
        assertThat(susc.getFechaFin()).isEqualTo(LocalDate.now().plusDays(14));
        assertThat(susc.getMontoPagado()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(susc.getMetodoPago()).isEqualTo("TRIAL_14_DIAS");
        assertThat(susc.getReferenciaPago()).isNull();

        // Debe poder operar endpoints protegidos sin bloqueo de permisos ni de suscripción
        mockMvc.perform(get("/api/almacenes")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/configuracion")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/saas/mi-suscripcion")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diasRestantes").value(14))
                .andExpect(jsonPath("$.fechaFin").value(LocalDate.now().plusDays(14).toString()));
    }

    @ParameterizedTest
    @CsvSource({
        "MENSUAL,19.00",
        "ANUAL,182.40"
    })
    @DisplayName("PaymentIntent de prueba confirma un upgrade y aplica inmediatamente los nuevos límites")
    void upgradePlan_conPagoSimulado_actualizaSuscripcionYLimites(String periodicidad, String monto) throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-UPGRADE-" + seq;
        String email = "upgrade-" + seq + "@example.com";
        String jsonRegistro = String.format("""
                {
                  "nit": "%s",
                  "razonSocial": "Empresa para Upgrade",
                  "planId": %d,
                  "adminNombre": "Lucía",
                  "adminApellido": "Paz",
                  "adminEmail": "%s",
                  "adminPassword": "Password123!"
                }
                """, nit, idPlanGratis, email);

        MvcResult registro = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonRegistro))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();

        MvcResult intentResult = mockMvc.perform(post("/api/saas/pagos/crear-intent")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"planId": %d, "periodicidad": "%s"}
                        """.formatted(idPlanBasico, periodicidad)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.amount").value(Double.parseDouble(monto)))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andReturn();
        String paymentIntentId = JsonPath.read(
                intentResult.getResponse().getContentAsString(), "$.paymentIntentId");

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "%s",
                          "paymentIntentId": "%s"
                        }
                        """.formatted(idPlanBasico, periodicidad, paymentIntentId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("BASICO"))
                .andExpect(jsonPath("$.usuarios.limite").value(15));

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(suscripcion.getEstado()).isEqualTo("ACTIVA");
        assertThat(suscripcion.getPeriodicidad()).isEqualTo(periodicidad);
        assertThat(suscripcion.getFechaInicio()).isEqualTo(LocalDate.now());
        LocalDate fechaEsperada = "ANUAL".equals(periodicidad)
                ? LocalDate.now().plusYears(1)
                : LocalDate.now().plusMonths(1);
        assertThat(suscripcion.getFechaFin()).isEqualTo(fechaEsperada);
        assertThat(suscripcion.getMontoPagado()).isEqualByComparingTo(monto);
        assertThat(suscripcion.getMetodoPago()).isEqualTo("TARJETA");
        assertThat(suscripcion.getPaymentIntentId()).isEqualTo(paymentIntentId);

        // El token del registro trae los módulos del plan anterior; al renovarlo llegan los nuevos.
        assertThat(modulosDelToken(token)).doesNotContain("DEMANDA_PEDIDOS");
        MvcResult renovado = mockMvc.perform(post("/api/auth/refresh")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.modulos", hasItem("DEMANDA_PEDIDOS")))
                .andReturn();
        String nuevoToken = JsonPath.read(renovado.getResponse().getContentAsString(), "$.accessToken");
        assertThat(modulosDelToken(nuevoToken)).contains("DEMANDA_PEDIDOS", "PROVEEDORES");
        mockMvc.perform(get("/api/pedidos-clientes").header("Authorization", "Bearer " + nuevoToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Renovar la sesión exige un token válido")
    void refresh_sinToken_devuelve401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @SuppressWarnings("unchecked")
    private static java.util.List<String> modulosDelToken(String token) {
        String carga = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]),
                java.nio.charset.StandardCharsets.UTF_8);
        return (java.util.List<String>) JsonPath.read(carga, "$.modulos");
    }

    @Test
    @DisplayName("Upgrade QR crea solicitud pendiente sin alterar plan, fechas ni acceso")
    void upgradeQr_creaSolicitudPendiente_sinCambiarPlanNiAcceso() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult registro = registrarGratisUpgrade(seq);
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-UPG-" + seq).orElseThrow();
        SuscripcionEmpresa antes = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        LocalDate fechaInicioOriginal = antes.getFechaInicio();
        String referencia = "upg-qr-" + seq + "-aB";

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "MENSUAL",
                          "metodoPago": "QR",
                          "comprobantePago": "%s"
                        }
                        """.formatted(idPlanBasico, referencia)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("GRATIS"))
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.solicitudUpgradePendiente.planSolicitadoNombre").value("BASICO"))
                .andExpect(jsonPath("$.solicitudUpgradePendiente.periodicidad").value("MENSUAL"))
                .andExpect(jsonPath("$.solicitudUpgradePendiente.referenciaPago")
                        .value(referencia.toUpperCase(Locale.ROOT)))
                .andExpect(jsonPath("$.solicitudUpgradePendiente.estado").value("PENDIENTE_VERIFICACION"));

        SuscripcionEmpresa despues = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(despues.getPlan().getNombre()).isEqualTo("GRATIS");
        assertThat(despues.getEstado()).isEqualTo("ACTIVA");
        assertThat(despues.getFechaInicio()).isEqualTo(fechaInicioOriginal);
        assertThat(despues.getFechaFin()).isEqualTo(LocalDate.now().plusDays(14));
        assertThat(despues.getMetodoPago()).isEqualTo("TRIAL_14_DIAS");
        assertThat(despues.getReferenciaPago()).isNull();
        assertThat(despues.getEstadoPago()).isNull();
        assertThat(despues.getMontoPagado()).isEqualByComparingTo(BigDecimal.ZERO);

        var solicitudes = solicitudUpgradeRepository.findByIdEmpresaOrderByIdDesc(empresa.getId());
        assertThat(solicitudes).hasSize(1);
        SolicitudUpgrade solicitud = solicitudes.get(0);
        assertThat(solicitud.getPlanSolicitado().getNombre()).isEqualTo("BASICO");
        assertThat(solicitud.getPeriodicidad()).isEqualTo("MENSUAL");
        assertThat(solicitud.getMonto()).isEqualByComparingTo("19.00");
        assertThat(solicitud.getMetodoPago()).isEqualTo("QR");
        assertThat(solicitud.getReferenciaPago()).isEqualTo(referencia.toUpperCase(Locale.ROOT));
        assertThat(solicitud.getEstado()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(solicitud.getFechaSolicitud()).isNotNull();
        assertThat(solicitud.getFechaResolucion()).isNull();

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "ANUAL",
                          "metodoPago": "TRANSFERENCIA",
                          "comprobantePago": "upg-dup-%d-001"
                        }
                        """.formatted(idPlanEnterprise, seq)))
                .andExpect(status().isConflict());
        assertThat(solicitudUpgradeRepository.findByIdEmpresaOrderByIdDesc(empresa.getId())).hasSize(1);

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/saas/mi-suscripcion")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.nombre").value("GRATIS"))
                .andExpect(jsonPath("$.solicitudUpgradePendiente.planSolicitadoNombre").value("BASICO"));
    }

    @Test
    @DisplayName("SUPER_ADMIN aprueba un upgrade QR, aplica plan y vigencia, y registra auditoría")
    void superAdmin_apruebaUpgradeQr_aplicaPlanYAudita() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult registro = registrarGratisUpgrade(seq);
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-UPG-" + seq).orElseThrow();
        String referencia = "upg-ok-" + seq + "-01";

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "ANUAL",
                          "metodoPago": "QR",
                          "comprobantePago": "%s"
                        }
                        """.formatted(idPlanBasico, referencia)))
                .andExpect(status().isOk());
        SolicitudUpgrade solicitud = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresa.getId(), "PENDIENTE_VERIFICACION")
                .orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin@nexomrp.com").roles("SUPER_ADMIN")))
                .andExpect(status().isNoContent());

        LocalDate hoy = LocalDate.now();
        SuscripcionEmpresa actualizada = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(actualizada.getPlan().getNombre()).isEqualTo("BASICO");
        assertThat(actualizada.getPeriodicidad()).isEqualTo("ANUAL");
        assertThat(actualizada.getEstado()).isEqualTo("ACTIVA");
        assertThat(actualizada.getEstadoPago()).isEqualTo("PAGADO");
        assertThat(actualizada.getFechaInicio()).isEqualTo(hoy);
        assertThat(actualizada.getFechaFin()).isEqualTo(hoy.plusYears(1));
        assertThat(actualizada.getMontoPagado()).isEqualByComparingTo("182.40");
        assertThat(actualizada.getMetodoPago()).isEqualTo("QR");
        assertThat(actualizada.getReferenciaPago()).isEqualTo(referencia.toUpperCase(Locale.ROOT));
        assertThat(actualizada.getPaymentIntentId()).isNull();

        SolicitudUpgrade aprobada = solicitudUpgradeRepository.findById(solicitud.getId()).orElseThrow();
        assertThat(aprobada.getEstado()).isEqualTo("APROBADA");
        assertThat(aprobada.getFechaResolucion()).isNotNull();
        assertThat(aprobada.getMotivoRechazo()).isNull();

        var auditoria = pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresa.getId());
        assertThat(auditoria).hasSize(1);
        PagoAuditoria log = auditoria.get(0);
        assertThat(log.getAccion()).isEqualTo("APROBAR_UPGRADE");
        assertThat(log.getIdSolicitudUpgrade()).isEqualTo(solicitud.getId());
        assertThat(log.getEstadoAnterior()).isEqualTo("ACTIVA");
        assertThat(log.getEstadoNuevo()).isEqualTo("ACTIVA");
        assertThat(log.getEstadoPagoAnterior()).isNull();
        assertThat(log.getEstadoPagoNuevo()).isEqualTo("PAGADO");

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SUPER_ADMIN rechaza un upgrade QR sin alterar plan ni acceso y audita el motivo")
    void superAdmin_rechazaUpgradeQr_noCambiaSuscripcion() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult registro = registrarGratisUpgrade(seq);
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-UPG-" + seq).orElseThrow();
        SuscripcionEmpresa antes = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        LocalDate fechaInicioOriginal = antes.getFechaInicio();

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "MENSUAL",
                          "metodoPago": "TRANSFERENCIA",
                          "comprobantePago": "upg-rej-%d-01"
                        }
                        """.formatted(idPlanBasico, seq)))
                .andExpect(status().isOk());
        SolicitudUpgrade solicitud = solicitudUpgradeRepository
                .findFirstByIdEmpresaAndEstadoOrderByIdDesc(empresa.getId(), "PENDIENTE_VERIFICACION")
                .orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/rechazar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"motivo":"Comprobante de upgrade ilegible"}
                        """))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa despues = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(despues.getPlan().getNombre()).isEqualTo("GRATIS");
        assertThat(despues.getEstado()).isEqualTo("ACTIVA");
        assertThat(despues.getFechaInicio()).isEqualTo(fechaInicioOriginal);
        assertThat(despues.getFechaFin()).isEqualTo(LocalDate.now().plusDays(14));
        assertThat(despues.getMetodoPago()).isEqualTo("TRIAL_14_DIAS");
        assertThat(despues.getReferenciaPago()).isNull();
        assertThat(despues.getEstadoPago()).isNull();
        assertThat(despues.getMontoPagado()).isEqualByComparingTo(BigDecimal.ZERO);

        SolicitudUpgrade rechazada = solicitudUpgradeRepository.findById(solicitud.getId()).orElseThrow();
        assertThat(rechazada.getEstado()).isEqualTo("RECHAZADA");
        assertThat(rechazada.getMotivoRechazo()).isEqualTo("Comprobante de upgrade ilegible");
        assertThat(rechazada.getFechaResolucion()).isNotNull();

        var auditoria = pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresa.getId());
        assertThat(auditoria).hasSize(1);
        PagoAuditoria log = auditoria.get(0);
        assertThat(log.getAccion()).isEqualTo("RECHAZAR_UPGRADE");
        assertThat(log.getIdSolicitudUpgrade()).isEqualTo(solicitud.getId());
        assertThat(log.getEstadoAnterior()).isEqualTo("ACTIVA");
        assertThat(log.getEstadoNuevo()).isEqualTo("ACTIVA");
        assertThat(log.getEstadoPagoAnterior()).isNull();
        assertThat(log.getEstadoPagoNuevo()).isNull();
        assertThat(log.getMotivo()).isEqualTo("Comprobante de upgrade ilegible");

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un comprobante de upgrade QR normalizado no puede reutilizarse en otra empresa")
    void upgradeQr_comprobanteNormalizadoDuplicado_devuelve409() throws Exception {
        long seqOriginal = SEQ.incrementAndGet();
        MvcResult registroOriginal = registrarGratisUpgrade(seqOriginal);
        String tokenOriginal = JsonPath.read(
                registroOriginal.getResponse().getContentAsString(), "$.accessToken");
        String referencia = "  dup-upg-" + seqOriginal + "-Ab  ";

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + tokenOriginal)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "MENSUAL",
                          "metodoPago": "QR",
                          "comprobantePago": "%s"
                        }
                        """.formatted(idPlanBasico, referencia)))
                .andExpect(status().isOk());

        long seqDuplicado = SEQ.incrementAndGet();
        MvcResult registroDuplicado = registrarGratisUpgrade(seqDuplicado);
        String tokenDuplicado = JsonPath.read(
                registroDuplicado.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresaDuplicada = empresaRepository.findByNit("NIT-UPG-" + seqDuplicado).orElseThrow();

        mockMvc.perform(post("/api/saas/upgrade")
                .header("Authorization", "Bearer " + tokenDuplicado)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nuevoPlanId": %d,
                          "periodicidad": "ANUAL",
                          "metodoPago": "TRANSFERENCIA",
                          "comprobantePago": "%s"
                        }
                        """.formatted(idPlanBasico, referencia.trim().toUpperCase(Locale.ROOT))))
                .andExpect(status().isConflict());

        assertThat(solicitudUpgradeRepository.findByIdEmpresaOrderByIdDesc(empresaDuplicada.getId())).isEmpty();
    }

    @ParameterizedTest(name = "{0} {1} -> monto {2}")
    @CsvSource({
        "BASICO,MENSUAL,19.00",
        "BASICO,ANUAL,182.40",
        "INTERMEDIO,MENSUAL,49.00",
        "INTERMEDIO,ANUAL,470.40",
        "AVANZADO,MENSUAL,99.00",
        "AVANZADO,ANUAL,950.40"
    })
    @DisplayName("Planes de pago: registro con payload del frontend (comprobantePago) respeta periodicidad y monto")
    void registroPlanesDePago_periodicidadYMonto(String plan, String periodicidad, String monto) throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-PAGO-" + seq;
        Long planId = planSuscripcionRepository.findByNombreIgnoreCase(plan).orElseThrow().getId();

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Empresa %s %s",
              "tipoRubro": "MANUFACTURA",
              "planId": %d,
              "metodoPago": "QR",
              "comprobantePago": "TX-%06d",
              "periodicidad": "%s",
              "adminNombre": "Ana",
              "adminApellido": "Lima",
              "adminEmail": "pago-%d@example.com",
              "adminPassword": "Password123!"
            }
            """, nit, plan, periodicidad, planId, seq, periodicidad, seq);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();
        SuscripcionEmpresa susc = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(susc.getPlan().getNombre()).isEqualTo(plan);
        assertThat(susc.getEstado()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(susc.getPeriodicidad()).isEqualTo(periodicidad);
        assertThat(susc.getMontoPagado()).isEqualByComparingTo(new BigDecimal(monto));
        LocalDate esperado = "ANUAL".equals(periodicidad)
                ? LocalDate.now().plusYears(1)
                : LocalDate.now().plusMonths(1);
        assertThat(susc.getFechaFin()).isEqualTo(esperado);
    }

    @Test
    @DisplayName("asegurarRolesBase crea los roles base faltantes y es idempotente")
    void rolesBase_seCreanSiFaltan() {
        rolBaseService.asegurarRolesBase();
        rolBaseService.asegurarRolesBase();
        bo.edu.uagrm.nexomrp.security.RolBaseService.ROLES_BASE.forEach(nombre ->
                assertThat(rolRepository.findByNombreIgnoreCase(nombre)).as(nombre).isPresent());

        Rol admin = rolRepository.findWithPermisosByNombre("ADMINISTRADOR").orElseThrow();
        assertThat(admin.getPermisos()).isNotEmpty();
        assertThat(admin.getPermisos().size()).isGreaterThanOrEqualTo(bo.edu.uagrm.nexomrp.security.RolBaseService.PERMISOS_CATALOGO.size());
    }

    @Test
    @DisplayName("Plan GRATIS sin método ni comprobante de pago se registra a costo $0 y fecha_fin nula")
    void registroGratis_sinDatosDePago() throws Exception {
        long seq = SEQ.incrementAndGet();
        String nit = "NIT-FREE2-" + seq;

        String json = String.format("""
            {
              "nit": "%s",
              "razonSocial": "Gratis Sin Pago",
              "planId": %d,
              "periodicidad": "MENSUAL",
              "adminNombre": "Luis",
              "adminApellido": "Soto",
              "adminEmail": "free2-%d@example.com",
              "adminPassword": "Password123!"
            }
            """, nit, idPlanGratis, seq);

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated());

        Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();
        SuscripcionEmpresa susc = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(susc.getFechaFin()).isEqualTo(LocalDate.now().plusDays(14));
        assertThat(susc.getMontoPagado()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(susc.getMetodoPago()).isEqualTo("TRIAL_14_DIAS");
        assertThat(susc.getReferenciaPago()).isNull();
    }

    @Test
    @DisplayName("Registro sin planId devuelve 400 y NIT duplicado devuelve 409 con mensaje claro")
    void registro_sinPlanId400_yDuplicado409ConMensaje() throws Exception {
        long seq = SEQ.incrementAndGet();
        String base = """
            {
              "nit": "%s",
              "razonSocial": "Empresa Mensaje",
              %s
              "adminNombre": "Ivo",
              "adminApellido": "Ruiz",
              "adminEmail": "%s",
              "adminPassword": "Password123!"
            }
            """;

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(base, "NIT-NP-" + seq, "", "np-" + seq + "@example.com")))
                .andExpect(status().isBadRequest());

        String conPlan = "\"planId\": " + idPlanGratis + ",";
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(base, "NIT-MSG-" + seq, conPlan, "msg-" + seq + "@example.com")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format(base, "NIT-MSG-" + seq, conPlan, "otro-" + seq + "@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("El NIT o el correo ya están registrados"));
    }

    private MvcResult registrarQrPendiente(long seq) throws Exception {
        return mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "QR",
                        "\"comprobantePago\": \"qr-upgrade-" + seq + "\",")))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private MvcResult registrarGratisUpgrade(long seq) throws Exception {
        return mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                        {
                          "nit": "NIT-UPG-%d",
                          "razonSocial": "Empresa Upgrade %d",
                          "planId": %d,
                          "adminNombre": "Mara",
                          "adminApellido": "Vega",
                          "adminEmail": "upg-%d@example.com",
                          "adminPassword": "Password123!"
                        }
                        """, seq, seq, idPlanGratis, seq)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String registroPagoJson(long seq, String metodo, String extra) {
        return String.format("""
            {
              "nit": "NIT-PAY-%d",
              "razonSocial": "Empresa Pago %d",
              "planId": %d,
              "metodoPago": "%s",
              "periodicidad": "MENSUAL",
              %s
              "adminNombre": "Eva",
              "adminApellido": "Rojas",
              "adminEmail": "pay-%d@example.com",
              "adminPassword": "Password123!"
            }
            """, seq, seq, idPlanBasico, metodo, extra, seq);
    }

    @Test
    @DisplayName("QR/TRANSFERENCIA sin comprobante válido (<6 alfanuméricos) devuelve 400")
    void registroQr_comprobanteInvalido_devuelve400() throws Exception {
        long seq = SEQ.incrementAndGet();
        for (String extra : new String[] {"", "\"comprobantePago\": \"12345\",", "\"comprobantePago\": \"AB 12 !!\","}) {
            mockMvc.perform(post("/api/saas/registro")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(registroPagoJson(seq, "QR", extra)))
                    .andExpect(status().isBadRequest());
        }
        assertThat(empresaRepository.findByNit("NIT-PAY-" + seq)).isEmpty();
    }

    @Test
    @DisplayName("QR con comprobante válido normaliza la referencia y marca el pago pendiente de verificación")
    void registroQr_comprobanteValido_guardaReferenciaNormalizada() throws Exception {
        long seq = SEQ.incrementAndGet();
        String referencia = "bnk-" + seq + "-998877";
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "QR", "\"comprobantePago\": \"" + referencia + "\",")))
                .andExpect(status().isCreated());

        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();
        SuscripcionEmpresa susc = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(susc.getMetodoPago()).isEqualTo("QR");
        assertThat(susc.getReferenciaPago()).isEqualTo(referencia.toUpperCase(Locale.ROOT));
        assertThat(susc.getEstadoPago()).isEqualTo("PENDIENTE_VERIFICACION");
    }

    @Test
    @DisplayName("Comprobante QR duplicado y variante con mayúsculas/espacios devuelven 409")
    void registroQr_comprobanteNormalizado_duplicado_devuelve409() throws Exception {
        long seqOriginal = SEQ.incrementAndGet();
        String referencia = "  ref-" + seqOriginal + "-abc  ";
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seqOriginal, "QR",
                        "\"comprobantePago\": \"" + referencia + "\",")))
                .andExpect(status().isCreated());

        Empresa empresaOriginal = empresaRepository.findByNit("NIT-PAY-" + seqOriginal).orElseThrow();
        SuscripcionEmpresa suscOriginal = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresaOriginal.getId()).orElseThrow();
        assertThat(suscOriginal.getReferenciaPago())
                .isEqualTo(referencia.trim().toUpperCase(Locale.ROOT));

        long seqMayusculas = SEQ.incrementAndGet();
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seqMayusculas, "QR",
                        "\"comprobantePago\": \"" + referencia.toUpperCase(Locale.ROOT) + "\",")))
                .andExpect(status().isConflict());

        long seqExacto = SEQ.incrementAndGet();
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seqExacto, "QR",
                        "\"comprobantePago\": \"" + referencia + "\",")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("QR pendiente bloquea rutas de negocio con 402 y permite consultar mi suscripción")
    void registroQr_pendiente_bloqueaNegocioYPermiteMiSuscripcion() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult result = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "QR",
                        "\"comprobantePago\": \"qr-pending-" + seq + "\",")))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_PENDIENTE_VERIFICACION"));

        mockMvc.perform(get("/api/saas/mi-suscripcion")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PENDIENTE_VERIFICACION"));

        // La apariencia de la empresa se sigue leyendo: no es operar
        mockMvc.perform(get("/api/tenant/ui-config")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un estado de suscripción desconocido falla cerrado y bloquea la operación")
    void estadoSuscripcionDesconocido_bloqueaOperacion() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult result = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "QR",
                        "\"comprobantePago\": \"qr-unknown-" + seq + "\",")))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");

        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId())
                .orElseThrow();
        suscripcion.setEstado("ESTADO_DESCONOCIDO");
        suscripcionEmpresaRepository.save(suscripcion);

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_INACTIVA"));
    }

    @Test
    @DisplayName("Un pago con fechaFin nula no se considera perpetuo")
    void pagoConFechaFinNula_noEsPerpetuo() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult result = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "QR",
                        "\"comprobantePago\": \"qr-null-fin-" + seq + "\",")))
                .andExpect(status().isCreated())
                .andReturn();
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");

        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();
        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId())
                .orElseThrow();
        suscripcion.setEstado("ACTIVA");
        suscripcion.setEstadoPago("PAGADO");
        suscripcion.setFechaFin(null);
        suscripcionEmpresaRepository.save(suscripcion);

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_INACTIVA"));
    }

    @Test
    @DisplayName("SUPER_ADMIN aprueba un pago QR pendiente, activa la suscripción y registra auditoría")
    void superAdmin_apruebaPagoPendiente_activaYAudita() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult registro = registrarQrPendiente(seq);
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();
        SuscripcionEmpresa pendiente = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(pendiente.getEstado()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(pendiente.getEstadoPago()).isEqualTo("PENDIENTE_VERIFICACION");

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin@nexomrp.com").roles("SUPER_ADMIN")))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa activa = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        LocalDate hoy = LocalDate.now();
        assertThat(activa.getEstado()).isEqualTo("ACTIVA");
        assertThat(activa.getEstadoPago()).isEqualTo("PAGADO");
        assertThat(activa.getFechaInicio()).isEqualTo(hoy);
        assertThat(activa.getFechaFin()).isEqualTo(hoy.plusMonths(1));

        var auditoria = pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresa.getId());
        assertThat(auditoria).hasSize(1);
        PagoAuditoria log = auditoria.get(0);
        assertThat(log.getAccion()).isEqualTo("APROBAR_PAGO");
        assertThat(log.getEstadoAnterior()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(log.getEstadoNuevo()).isEqualTo("ACTIVA");
        assertThat(log.getEstadoPagoAnterior()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(log.getEstadoPagoNuevo()).isEqualTo("PAGADO");
        assertThat(log.getIpOrigen()).isNotBlank();
        assertThat(log.getFechaUtc()).isNotNull();

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SUPER_ADMIN rechaza un pago pendiente con motivo, cancela la suscripción y audita")
    void superAdmin_rechazaPagoPendiente_cancelaYAudita() throws Exception {
        long seq = SEQ.incrementAndGet();
        MvcResult registro = registrarQrPendiente(seq);
        String token = JsonPath.read(registro.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/rechazar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin@nexomrp.com").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"motivo":"Comprobante ilegible"}
                        """))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa cancelada = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(cancelada.getEstado()).isEqualTo("CANCELADA");
        assertThat(cancelada.getEstadoPago()).isEqualTo("RECHAZADO");

        var auditoria = pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresa.getId());
        assertThat(auditoria).hasSize(1);
        PagoAuditoria log = auditoria.get(0);
        assertThat(log.getAccion()).isEqualTo("RECHAZAR_PAGO");
        assertThat(log.getEstadoAnterior()).isEqualTo("PENDIENTE_VERIFICACION");
        assertThat(log.getEstadoNuevo()).isEqualTo("CANCELADA");
        assertThat(log.getEstadoPagoNuevo()).isEqualTo("RECHAZADO");
        assertThat(log.getMotivo()).isEqualTo("Comprobante ilegible");

        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.codigo").value("SUSCRIPCION_INACTIVA"));
    }

    @Test
    @DisplayName("Aprobar pago exige SUPER_ADMIN y una suscripción pendiente")
    void aprobarPago_exigeSuperAdminYPendiente() throws Exception {
        long seq = SEQ.incrementAndGet();
        registrarQrPendiente(seq);
        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("admin-" + seq).roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Rechazar pago exige motivo y una suscripción pendiente")
    void rechazarPago_exigeMotivoYPendiente() throws Exception {
        long seq = SEQ.incrementAndGet();
        registrarQrPendiente(seq);
        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/rechazar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"motivo":"   "}
                        """))
                .andExpect(status().isBadRequest());
        assertThat(pagoAuditoriaRepository.findByIdEmpresaOrderByIdDesc(empresa.getId())).isEmpty();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/rechazar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"motivo":"Datos del depósito no coinciden"}
                        """))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/rechazar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"motivo":"Segundo intento"}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Reactivar una suscripción VENCIDA renueva fechas y suspender limpia el estado de pago")
    void reactivarVencida_renuevaFechas_ySuspenderLimpiaPago() throws Exception {
        long seq = SEQ.incrementAndGet();
        registrarQrPendiente(seq);
        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/aprobar-pago", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa suscripcion = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        suscripcion.setEstado("VENCIDA");
        suscripcion.setEstadoPago(null);
        suscripcion.setFechaFin(LocalDate.now().minusMonths(2));
        suscripcionEmpresaRepository.save(suscripcion);

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/estado", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nuevoEstado":"ACTIVA","motivo":"Renovación verificada"}
                        """))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa reactivada = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        LocalDate hoy = LocalDate.now();
        assertThat(reactivada.getEstado()).isEqualTo("ACTIVA");
        assertThat(reactivada.getEstadoPago()).isEqualTo("PAGADO");
        assertThat(reactivada.getFechaInicio()).isEqualTo(hoy);
        assertThat(reactivada.getFechaFin()).isEqualTo(hoy.plusMonths(1));

        mockMvc.perform(patch("/api/saas/superadmin/tenants/{idEmpresa}/estado", empresa.getId())
                .with(SecurityMockMvcRequestPostProcessors.user("superadmin").roles("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nuevoEstado":"SUSPENDIDA","motivo":"Revisión interna"}
                        """))
                .andExpect(status().isNoContent());

        SuscripcionEmpresa suspendida = suscripcionEmpresaRepository
                .findFirstByEmpresaIdOrderByIdDesc(empresa.getId()).orElseThrow();
        assertThat(suspendida.getEstado()).isEqualTo("SUSPENDIDA");
        assertThat(suspendida.getEstadoPago()).isNull();
    }

    @Test
    @DisplayName("Dos registros GRATIS con la misma referencia se crean y guardan referencia nula")
    void registroGratis_dosEmpresasConMismaReferencia_referenciaNula() throws Exception {
        long referencia = SEQ.incrementAndGet();
        for (int i = 0; i < 2; i++) {
            long seq = SEQ.incrementAndGet();
            String nit = "NIT-FREE-REF-" + seq;
            String json = String.format("""
                {
                  "nit": "%s",
                  "razonSocial": "Gratis Referencia %d",
                  "planId": %d,
                  "metodoPago": "GRATIS_PERMANENTE",
                  "referenciaPago": "MISMA-REF-%d",
                  "adminNombre": "Ana",
                  "adminApellido": "Paz",
                  "adminEmail": "free-ref-%d@example.com",
                  "adminPassword": "Password123!"
                }
                """, nit, seq, idPlanGratis, referencia, seq);

            mockMvc.perform(post("/api/saas/registro")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json))
                    .andExpect(status().isCreated());

            Empresa empresa = empresaRepository.findByNit(nit).orElseThrow();
            SuscripcionEmpresa susc = suscripcionEmpresaRepository
                    .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
            assertThat(susc.getMetodoPago()).isEqualTo("TRIAL_14_DIAS");
            assertThat(susc.getReferenciaPago()).isNull();
        }
    }

    @Test
    @DisplayName("TARJETA sin PaymentIntent válido devuelve 400; con intent público del mismo correo registra")
    void registroTarjeta_requierePaymentIntentDelMismoCorreo() throws Exception {
        long seq = SEQ.incrementAndGet();
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "TARJETA", "")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "TARJETA", "\"paymentIntentId\": \"pi_mock_inexistente\",")))
                .andExpect(status().isBadRequest());

        MvcResult intent = mockMvc.perform(post("/api/saas/pagos/crear-intent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"planId": %d, "periodicidad": "MENSUAL", "email": "pay-%d@example.com"}
                        """.formatted(idPlanBasico, seq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSecret").value(org.hamcrest.Matchers.startsWith("pi_mock_secret_")))
                .andReturn();
        String intentId = JsonPath.read(intent.getResponse().getContentAsString(), "$.paymentIntentId");

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "TARJETA", "\"paymentIntentId\": \"" + intentId + "\",")))
                .andExpect(status().isCreated());

        Empresa empresa = empresaRepository.findByNit("NIT-PAY-" + seq).orElseThrow();
        SuscripcionEmpresa susc = suscripcionEmpresaRepository
                .findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId()).orElseThrow();
        assertThat(susc.getPaymentIntentId()).isEqualTo(intentId);
        assertThat(susc.getEstadoPago()).isEqualTo("PAGADO");
        assertThat(susc.getReferenciaPago()).isNull();
    }

    @Test
    @DisplayName("crear-intent público exige correo y el PaymentIntent de otro correo es rechazado")
    void crearIntentPublico_exigeCorreo_yNoSeReutilizaEntreCorreos() throws Exception {
        long seq = SEQ.incrementAndGet();
        mockMvc.perform(post("/api/saas/pagos/crear-intent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"planId\": %d, \"periodicidad\": \"MENSUAL\"}".formatted(idPlanBasico)))
                .andExpect(status().isBadRequest());

        MvcResult intent = mockMvc.perform(post("/api/saas/pagos/crear-intent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"planId": %d, "periodicidad": "MENSUAL", "email": "otro-%d@example.com"}
                        """.formatted(idPlanBasico, seq)))
                .andExpect(status().isOk())
                .andReturn();
        String intentId = JsonPath.read(intent.getResponse().getContentAsString(), "$.paymentIntentId");

        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registroPagoJson(seq, "TARJETA", "\"paymentIntentId\": \"" + intentId + "\",")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("info-qr es público y devuelve monto, cuenta, titular, glosa NEXO-{NIT}-{PLAN} y payload")
    void infoQr_publico_devuelveDatosDePago() throws Exception {
        mockMvc.perform(get("/api/saas/pagos/info-qr")
                .param("planId", String.valueOf(idPlanBasico))
                .param("periodo", "ANUAL")
                .param("nit", "123-456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monto").value(182.4))
                .andExpect(jsonPath("$.titular").value("Nexo MRP S.R.L."))
                .andExpect(jsonPath("$.glosa").value("NEXO-123456-BASICO"))
                .andExpect(jsonPath("$.qrPayload").value(org.hamcrest.Matchers.containsString("NEXO-123456-BASICO")));

        mockMvc.perform(get("/api/saas/pagos/info-qr")
                .param("planId", String.valueOf(idPlanGratis))
                .param("periodo", "MENSUAL"))
                .andExpect(status().isBadRequest());
    }
}
