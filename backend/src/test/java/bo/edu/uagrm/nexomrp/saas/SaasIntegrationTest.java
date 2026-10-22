package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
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
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private ParametroSistemaRepository parametroSistemaRepository;

    @Autowired
    private CalendarioFabricaRepository calendarioFabricaRepository;

    @Autowired
    private SaasDataInitializer saasDataInitializer;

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

        idPlanBasico = planSuscripcionRepository.findByNombreIgnoreCase("BASICO")
                .orElseThrow().getId();
        idPlanEnterprise = planSuscripcionRepository.findByNombreIgnoreCase("ENTERPRISE")
                .orElseThrow().getId();
    }

    @Test
    @DisplayName("GET /api/saas/planes es público y retorna los 3 planes estándar")
    void obtenerPlanes_publico_retornaPlanes() throws Exception {
        mockMvc.perform(get("/api/saas/planes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].maxUsuarios").value(3))
                .andExpect(jsonPath("$[?(@.nombre == 'BASICO')].maxAlmacenes").value(1))
                .andExpect(jsonPath("$[?(@.nombre == 'ENTERPRISE')].precioMensual").value(349.00));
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
              "metodoPago": "TARJETA",
              "referenciaPago": "REF-PAY-OK-01",
              "adminNombre": "Carlos",
              "adminApellido": "Montaño",
              "adminEmail": "%s",
              "adminPassword": "Password123!",
              "adminTelefono": "77889900"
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

        // Verificar Suscripción ACTIVA
        Optional<SuscripcionEmpresa> suscOpt = suscripcionEmpresaRepository.findTopByEmpresaIdOrderByFechaFinDesc(empresa.getId());
        assertThat(suscOpt).isPresent();
        assertThat(suscOpt.get().getEstado()).isEqualTo("ACTIVA");
        assertThat(suscOpt.get().getPlan().getNombre()).isEqualTo("BASICO");
        assertThat(suscOpt.get().getMontoPagado()).isEqualByComparingTo(new BigDecimal("49.00"));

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
              "metodoPago": "TARJETA",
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
            """, nit, idPlanBasico, email);

        MvcResult regResult = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(regResult.getResponse().getContentAsString(), "$.accessToken");

        // Crear el 1er almacén (permitido: límite en BASICO es 1)
        mockMvc.perform(post("/api/almacenes")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Almacen Permitido " + seq + "\"}"))
                .andExpect(status().isCreated());

        // Intentar crear el 2do almacén (debe ser bloqueado por límite de plan)
        mockMvc.perform(post("/api/almacenes")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Almacen Excedido " + seq + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("LIMITE_PLAN_EXCEDIDO"))
                .andExpect(jsonPath("$.recurso").value("almacenes"))
                .andExpect(jsonPath("$.limite").value(1));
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
              "metodoPago": "TARJETA",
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
              "metodoPago": "TARJETA",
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
              "metodoPago": "TARJETA",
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
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.diasRestantes").isNumber())
                .andExpect(jsonPath("$.usuarios.usados").value(1))
                .andExpect(jsonPath("$.usuarios.limite").value(3))
                .andExpect(jsonPath("$.usuarios.ilimitado").value(false))
                .andExpect(jsonPath("$.almacenes.usados").value(0))
                .andExpect(jsonPath("$.almacenes.limite").value(1));
    }
}
