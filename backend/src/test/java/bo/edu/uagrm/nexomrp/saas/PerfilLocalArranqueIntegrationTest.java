package bo.edu.uagrm.nexomrp.saas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

/** El perfil local arranca con una base vacía y siembra la empresa principal, como le pasa a quien clona el proyecto. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:perfil-local-nuevo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.h2.console.enabled=false"
})
@ActiveProfiles("local")
class PerfilLocalArranqueIntegrationTest {

    @Autowired
    private ArticuloRepository articuloRepository;

    @Test
    void siembraLaEmpresaPrincipalEnUnaBaseNueva() {
        long[] articulos = new long[1];
        TenantContext.runAs(1L, () -> articulos[0] = articuloRepository.count());

        assertThat(articulos[0]).isPositive();
    }
}
