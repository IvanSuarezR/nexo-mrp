package bo.edu.uagrm.nexomrp.inventory.fisico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Arrays;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-15: toma de inventario, conteo, diferencias y ajuste aprobado. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TomaInventarioIntegrationTest {

    private static final String ALMACENERO = "luis.almacen@nexo.test";

    @Autowired MockMvc mockMvc;
    @Autowired TomaInventarioRepository tomaRepository;
    @Autowired MovimientoInventarioRepository movimientoRepository;
    @Autowired StockRepository stockRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired NotificacionRepository notificacionRepository;

    private Articulo pino;
    private Articulo cola;
    private Almacen almacen;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        usuarioRepository.save(new Usuario("Luis", "Almacén", ALMACENERO, "hash"));
        UnidadMedida u = unidadRepository.save(new UnidadMedida("Pieza toma", "pzt"));
        pino = articuloRepository.save(new Articulo(u, "MP-PINO-TI", "Pino", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 3, BigDecimal.ONE));
        cola = articuloRepository.save(new Articulo(u, "MP-COLA-TI", "Cola", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 3, BigDecimal.ONE));
        almacen = almacenRepository.save(new Almacen("Depósito TI"));
        Stock s1 = new Stock(pino, almacen);
        s1.setCantidadDisponible(new BigDecimal("50"));
        stockRepository.save(s1);
        Stock s2 = new Stock(cola, almacen);
        s2.setCantidadDisponible(new BigDecimal("10"));
        stockRepository.save(s2);
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        tomaRepository.deleteAll();
        movimientoRepository.deleteAll();
        stockRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        usuarioRepository.findByEmailIgnoreCase(ALMACENERO).ifPresent(usuarioRepository::delete);
    }

    private static RequestPostProcessor como(String... permisos) {
        return user(ALMACENERO).authorities(Arrays.stream(permisos).map(p -> new SimpleGrantedAuthority("PERMISO_" + p)).toList());
    }

    @Test
    void lasDiferenciasSeAjustanSoloAlAprobarYConSuOrigen() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/inventario-fisico").with(como("INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"almacenId\": %d}".formatted(almacen.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(Matchers.startsWith("TI-")))
                .andExpect(jsonPath("$.lineas.length()").value(2))
                .andReturn();
        TenantContext.setTenantId(1L);
        long id = ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
        long lineaPino = ((Number) ((net.minidev.json.JSONArray) JsonPath.read(r.getResponse().getContentAsString(),
                "$.lineas[?(@.codigo == 'MP-PINO-TI')].id")).getFirst()).longValue();
        long lineaCola = ((Number) ((net.minidev.json.JSONArray) JsonPath.read(r.getResponse().getContentAsString(),
                "$.lineas[?(@.codigo == 'MP-COLA-TI')].id")).getFirst()).longValue();

        // Otra toma del mismo almacén no se abre mientras haya una abierta.
        mockMvc.perform(post("/api/inventario-fisico").with(como("INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"almacenId\": %d}".formatted(almacen.getId())))
                .andExpect(status().isConflict());

        // Faltan 3 de pino y sobran 2 de cola.
        mockMvc.perform(put("/api/inventario-fisico/" + id + "/conteos").with(como("INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"lineaId\": %d, \"cantidadContada\": 47}, {\"lineaId\": %d, \"cantidadContada\": 12}]"
                                .formatted(lineaPino, lineaCola)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas[?(@.codigo == 'MP-PINO-TI')].diferencia").value(-3.0));
        TenantContext.setTenantId(1L);
        assertThat(movimientoRepository.count()).isZero();

        // Contar no es aprobar.
        mockMvc.perform(post("/api/inventario-fisico/" + id + "/aprobar").with(como("INVENTARIO_CREAR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/inventario-fisico/" + id + "/aprobar").with(como("INVENTARIO_AJUSTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"));

        TenantContext.setTenantId(1L);
        assertThat(stockRepository.obtenerDisponible(pino.getId(), almacen.getId())).isEqualByComparingTo("47");
        assertThat(stockRepository.obtenerDisponible(cola.getId(), almacen.getId())).isEqualByComparingTo("12");
        assertThat(movimientoRepository.findAll()).hasSize(2).allSatisfy(m -> {
            assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.INVENTARIO_FISICO);
            assertThat(m.getReferencia()).startsWith("TI-");
        }).extracting(m -> m.getTipo()).containsExactlyInAnyOrder(TipoMovimiento.AJUSTE_NEGATIVO, TipoMovimiento.AJUSTE_POSITIVO);

        mockMvc.perform(put("/api/inventario-fisico/" + id + "/conteos").with(como("INVENTARIO_CREAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isConflict());
    }
}
