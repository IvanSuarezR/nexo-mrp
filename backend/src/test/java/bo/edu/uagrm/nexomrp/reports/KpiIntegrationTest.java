package bo.edu.uagrm.nexomrp.reports;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;

/** HU-39: los cuatro indicadores del tablero, con datos y sin datos. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class KpiIntegrationTest {

    private static final String ANALISTA = "analista.kpi@nexo.test";

    @Autowired MockMvc mockMvc;
    @Autowired PedidoClienteRepository pedidoRepository;
    @Autowired UsuarioRepository usuarioRepository;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        pedidoRepository.deleteAll();
        usuarioRepository.findByEmailIgnoreCase(ANALISTA)
                .orElseGet(() -> usuarioRepository.save(new Usuario("Ana", "Lista", ANALISTA, "hash")));
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        pedidoRepository.deleteAll();
        TenantContext.clear();
    }

    @Test
    void nivelDeServicioCuentaLosPedidosComprometidosQueSeCompletaron() throws Exception {
        LocalDate hoy = LocalDate.now();
        for (int i = 0; i < 4; i++) {
            PedidoCliente p = new PedidoCliente("PED-KPI-" + i, "Cliente " + i, hoy.minusDays(5 + i));
            p.setEstado(i < 3 ? EstadoPedido.COMPLETADO : EstadoPedido.CONFIRMADO);
            pedidoRepository.save(p);
        }
        PedidoCliente cancelado = new PedidoCliente("PED-KPI-X", "Cliente X", hoy.minusDays(2));
        cancelado.setEstado(EstadoPedido.CANCELADO);
        pedidoRepository.save(cancelado);

        mockMvc.perform(get("/api/reportes/kpis").with(user(ANALISTA).authorities(() -> "PERMISO_REPORTES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indicadores.length()").value(4))
                .andExpect(jsonPath("$.indicadores[?(@.clave == 'NIVEL_SERVICIO')].valor").value(75.0))
                .andExpect(jsonPath("$.indicadores[?(@.clave == 'NIVEL_SERVICIO')].estado").value("MAL"))
                .andExpect(jsonPath("$.indicadores[?(@.clave == 'NIVEL_SERVICIO')].detalle")
                        .value("3 de 4 pedidos comprometidos hasta hoy están completados."))
                .andExpect(jsonPath("$.indicadores[?(@.clave == 'PRODUCCION_A_TIEMPO')].estado").value("SIN_DATOS"));

        mockMvc.perform(get("/api/reportes/kpis").with(user(ANALISTA)))
                .andExpect(status().isForbidden());
    }
}
