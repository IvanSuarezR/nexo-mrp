package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ModificarSuscripcionRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.MovimientoSuscripcion;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.RegistroEmpresaRequest;
import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.TenantDetalleResponse;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;

/**
 * El ajuste de la suscripción por el Super Admin sobre PostgreSQL real con Flyway: la auditoría de pagos
 * tiene una restricción de acciones que H2 no aplica. Se activa con NEXOMRP_TEST_POSTGRES_URL apuntando a
 * una base de prueba.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-postgres-suficientemente-larga-123456",
        "stripe.mock-enabled=true",
        "stripe.mock-allowed=true"
})
@ActiveProfiles("postgres")
@EnabledIfEnvironmentVariable(named = "NEXOMRP_TEST_POSTGRES_URL", matches = ".+")
class AjusteSuscripcionPostgresIntegrationTest {

    @Autowired
    private SaasService saasService;

    @Autowired
    private PlanSuscripcionRepository planes;

    @Autowired
    private EmpresaRepository empresas;

    @DynamicPropertySource
    static void postgresTestProperties(DynamicPropertyRegistry registry) {
        String url = System.getenv("NEXOMRP_TEST_POSTGRES_URL");
        String database = url.substring(url.lastIndexOf('/') + 1).split("\\?")[0].toLowerCase();
        if (!database.contains("test")) {
            throw new IllegalStateException(
                    "NEXOMRP_TEST_POSTGRES_URL debe apuntar a una base de datos aislada cuyo nombre incluya 'test'.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_USERNAME", ""));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("NEXOMRP_TEST_POSTGRES_PASSWORD", ""));
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Test
    void elAjusteDelSuperAdminQuedaEnLaAuditoriaDePagos() {
        long n = System.currentTimeMillis();
        String nit = "NIT-AJUSTE-" + n;
        PlanSuscripcion gratis = planes.findByNombreIgnoreCase("GRATIS").orElseThrow();
        PlanSuscripcion basico = planes.findByNombreIgnoreCase("BASICO").orElseThrow();
        saasService.registrarEmpresa(new RegistroEmpresaRequest(nit, "Empresa de ajuste " + n, null, null, null,
                gratis.getId(), null, null, null, "Ana", "Roca", "ajuste-" + n + "@empresa.test", "Password123!",
                null, null, null));
        Empresa empresa = empresas.findByNit(nit).orElseThrow();
        LocalDate vigencia = LocalDate.now().plusYears(1);

        TenantDetalleResponse detalle = saasService.modificarSuscripcion(empresa.getId(),
                new ModificarSuscripcionRequest(basico.getId(), "ANUAL", vigencia, "Cortesía por migración"), "127.0.0.1");

        assertThat(detalle.suscripcion().plan()).isEqualToIgnoringCase("BASICO");
        assertThat(detalle.suscripcion().fechaFin()).isEqualTo(vigencia);
        assertThat(detalle.historial()).extracting(MovimientoSuscripcion::accion).contains("AJUSTE_SUPER_ADMIN");
    }
}
