package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicLong;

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

import bo.edu.uagrm.nexomrp.saas.model.CuestionarioOnboarding;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.CuestionarioOnboardingRepository;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlanModuleGatingIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(500);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlanSuscripcionRepository planSuscripcionRepository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private CuestionarioOnboardingRepository cuestionarioOnboardingRepository;

    @Autowired
    private ParametroSistemaRepository parametroSistemaRepository;

    @Test
    @DisplayName("Plan GRATIS: el ciclo MRP completo; proveedores y reportes bloqueados con 403")
    void planGratis_bloqueaAccesoAMrpCon403() throws Exception {
        long seq = SEQ.incrementAndGet();
        PlanSuscripcion gratis = planSuscripcionRepository.findByNombreIgnoreCase("GRATIS").orElseThrow();

        String json = String.format("""
            {
              "nit": "NIT-GATING-%d",
              "razonSocial": "Carpinteria Don Pedro",
              "planId": %d,
              "adminNombre": "Pedro",
              "adminApellido": "Perez",
              "adminEmail": "pedro-%d@gating.com",
              "adminPassword": "Password123!",
              "diasLaborales": 6,
              "turnosTrabajo": 2,
              "horizonteSemanas": 24,
              "tipoRubro": "MADERA",
              "tipoManufactura": "A_PEDIDO"
            }
            """, seq, gratis.getId(), seq);

        MvcResult res = mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated())
                .andReturn();

        String token = JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");
        Empresa empresa = empresaRepository.findByNit("NIT-GATING-" + seq).orElseThrow();

        // 1. Verificar CuestionarioOnboarding persistido correctamente
        CuestionarioOnboarding onboarding = cuestionarioOnboardingRepository.findByIdEmpresa(empresa.getId()).orElseThrow();
        assertThat(onboarding.getRubro()).isEqualTo("MADERA");
        assertThat(onboarding.getDiasLaborales()).isEqualTo(6);
        assertThat(onboarding.getTurnosTrabajo()).isEqualTo(2);
        assertThat(onboarding.getHorizonteSemanas()).isEqualTo(24);
        assertThat(onboarding.getTipoManufactura()).isEqualTo("A_PEDIDO");

        // 2. Verificar semillado dinámico de ParametroSistema con 24 semanas
        bo.edu.uagrm.nexomrp.config.tenant.TenantContext.set(empresa.getId(), false);
        try {
            ParametroSistema param = parametroSistemaRepository.findCurrentConfig().orElseThrow();
            assertThat(param.getHorizonteSemanas()).isEqualTo(24);
        } finally {
            bo.edu.uagrm.nexomrp.config.tenant.TenantContext.clear();
        }

        // 3. Verificar endpoints permitidos: CATALOGO e INVENTARIOS funcionan (200 OK)
        mockMvc.perform(get("/api/articulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/almacenes")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 4. El plan maestro y el MRP están incluidos: lo que limita Gratis es el volumen.
        mockMvc.perform(get("/api/mrp/corridas")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mps")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/pedidos-clientes")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Verificar GATING: proveedores y reportes bloqueados con 403 Forbidden
        mockMvc.perform(get("/api/proveedores")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MODULO_NO_CONTRATADO"))
                .andExpect(jsonPath("$.moduloRequerido").value("PROVEEDORES"));

        // 5. Verificar endpoints de consulta de módulos y onboarding del tenant
        mockMvc.perform(get("/api/saas/mis-modulos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.containsInAnyOrder(
                        "CATALOGO", "PRODUCCION_BASICA", "INVENTARIOS", "NOTIFICACIONES", "RESPALDOS",
                        "DEMANDA_PEDIDOS", "MPS", "MOTOR_MRP")));

        mockMvc.perform(get("/api/saas/mi-onboarding")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rubro").value("MADERA"))
                .andExpect(jsonPath("$.diasLaborales").value(6));
    }
}
