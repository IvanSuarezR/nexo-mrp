package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.service.SaasDataInitializer;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportePlataformaIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(5000);
    private static final String RUTA = "/api/saas/superadmin/reporte";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlanSuscripcionRepository planSuscripcionRepository;

    @Autowired
    private SaasDataInitializer saasDataInitializer;

    private String razonSocial;

    @BeforeEach
    void registrarEmpresa() throws Exception {
        saasDataInitializer.run(null);
        long seq = SEQ.incrementAndGet();
        razonSocial = "Reporte Plataforma " + seq;
        Long planGratis = planSuscripcionRepository.findByNombreIgnoreCase("GRATIS").orElseThrow().getId();
        mockMvc.perform(post("/api/saas/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                      "nit": "%d",
                      "razonSocial": "%s",
                      "planId": %d,
                      "adminNombre": "Admin",
                      "adminApellido": "Reporte",
                      "adminEmail": "reporte-%d@example.com",
                      "adminPassword": "Password123!",
                      "ciudad": "Tarija",
                      "correoEmpresa": "contacto-%d@example.com",
                      "telefonoEmpresa": "4 6612345"
                    }
                    """, 7_000_000_000L + seq, razonSocial, planGratis, seq, seq)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("El Super Admin ve indicadores globales por plan y estado, y los filtros los acotan")
    void superAdmin_indicadoresConFiltros() throws Exception {
        mockMvc.perform(get(RUTA).with(user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresas").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.porPlan[?(@.clave == 'GRATIS')].empresas").exists())
                .andExpect(jsonPath("$.ingresoMensualEstimado").isNumber());

        mockMvc.perform(get(RUTA).param("texto", razonSocial).with(user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresas").value(1))
                .andExpect(jsonPath("$.empresasActivas").value(1))
                .andExpect(jsonPath("$.usuarios").value(1))
                .andExpect(jsonPath("$.nuevasEn30Dias").value(1))
                .andExpect(jsonPath("$.porPlan[0].clave").value("GRATIS"))
                .andExpect(jsonPath("$.porEstado[0].clave").value("ACTIVA"));

        mockMvc.perform(get(RUTA).param("texto", razonSocial).param("plan", "AVANZADO")
                        .with(user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresas").value(0));
    }

    @Test
    @DisplayName("La exportación a Excel y PDF respeta los filtros aplicados")
    void superAdmin_exportaExcelYPdfFiltrados() throws Exception {
        byte[] excel = mockMvc.perform(get(RUTA + "/export").param("formato", "xlsx").param("texto", razonSocial)
                        .with(user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            Sheet empresas = libro.getSheet("Empresas");
            assertThat(empresas.getLastRowNum()).isEqualTo(1);
            assertThat(empresas.getRow(1).getCell(0).getStringCellValue()).isEqualTo(razonSocial);
            assertThat(empresas.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Tarija");
            assertThat(libro.getSheet("Resumen").getRow(1).getCell(0).getStringCellValue()).contains(razonSocial);
        }

        byte[] pdf = mockMvc.perform(get(RUTA + "/export").param("formato", "pdf").param("texto", razonSocial)
                        .with(user("superadmin").roles("SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
    }

    @Test
    @DisplayName("Los reportes de la plataforma son exclusivos del Super Admin")
    void soloSuperAdmin() throws Exception {
        mockMvc.perform(get(RUTA).with(user("admin-empresa").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(RUTA + "/export").with(user("admin-empresa").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(RUTA))
                .andExpect(status().isUnauthorized());
    }
}
