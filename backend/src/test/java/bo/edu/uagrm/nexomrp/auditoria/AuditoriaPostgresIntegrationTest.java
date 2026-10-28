package bo.edu.uagrm.nexomrp.auditoria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * HU-50 sobre PostgreSQL real con Flyway: la base de datos rechaza modificar, borrar o vaciar la
 * bitácora. Se activa con NEXOMRP_TEST_POSTGRES_URL apuntando a una base de prueba.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=clave-de-prueba-postgres-suficientemente-larga-123456",
        "stripe.mock-enabled=true",
        "stripe.mock-allowed=true"
})
@ActiveProfiles("postgres")
@EnabledIfEnvironmentVariable(named = "NEXOMRP_TEST_POSTGRES_URL", matches = ".+")
class AuditoriaPostgresIntegrationTest {

    @Autowired
    private AuditoriaService auditoriaService;

    @Autowired
    private JdbcTemplate jdbc;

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
    void laBaseRechazaModificarBorrarOVaciarLaBitacora() {
        auditoriaService.registrar(new EventoAuditoria(1L, "pg@empresa.test",
                Instant.now().truncatedTo(ChronoUnit.MILLIS), "127.0.0.1", "JUnit", "POST", "/api/articulos",
                "CREAR", null, "articulos", null, 201, "{\"codigo\":\"PG-1\"}"));
        Long id = jdbc.queryForObject("SELECT MAX(id_registro) FROM bitacora_auditoria", Long.class);

        assertThatThrownBy(() -> jdbc.update("UPDATE bitacora_auditoria SET datos = 'x' WHERE id_registro = ?", id))
                .rootCause().hasMessageContaining("inmutable");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM bitacora_auditoria WHERE id_registro = ?", id))
                .rootCause().hasMessageContaining("inmutable");
        assertThatThrownBy(() -> jdbc.execute("TRUNCATE bitacora_auditoria"))
                .rootCause().hasMessageContaining("inmutable");
        assertThat(auditoriaService.verificar(1L).integra()).isTrue();
    }
}
