package bo.edu.uagrm.nexomrp.mrp;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;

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

import com.jayway.jsonpath.JsonPath;

import bo.edu.uagrm.nexomrp.bom.Bom;
import bo.edu.uagrm.nexomrp.bom.BomDetalle;
import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.bom.EstadoBom;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-24: una simulación con más demanda se compara contra la corrida oficial. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ComparacionCorridasIntegrationTest {

    private static final String PLANIFICADOR = "simula@nexo.test";

    @Autowired MockMvc mockMvc;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired BomRepository bomRepository;
    @Autowired BomDetalleRepository detalleRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired PlanMaestroProduccionRepository mpsRepository;
    @Autowired MrpCorridaRepository corridaRepository;
    @Autowired MrpMatrizPeriodoRepository matrizRepository;
    @Autowired OrdenPlanificadaMrpRepository ordenRepository;
    @Autowired MensajeExcepcionMrpRepository excepcionRepository;
    @Autowired MrpPeggingRepository peggingRepository;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired PedidoClienteRepository pedidoRepository;
    @Autowired MovimientoInventarioRepository movimientoRepository;
    @Autowired StockRepository stockRepository;

    private Articulo silla;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        usuarioRepository.findByEmailIgnoreCase(PLANIFICADOR)
                .orElseGet(() -> usuarioRepository.save(new Usuario("Sim", "Ula", PLANIFICADOR, "hash")));
        UnidadMedida u = unidadRepository.save(new UnidadMedida("Pieza sim", "pzs"));
        silla = articuloRepository.save(new Articulo(u, "PT-SILLA-SIM", "Silla", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 0, BigDecimal.ONE));
        Articulo pino = new Articulo(u, "MP-PINO-SIM", "Pino", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 0,
                BigDecimal.ONE);
        pino.setLowLevelCode(1);
        pino = articuloRepository.save(pino);
        Bom bom = new Bom(silla);
        bom.setEstado(EstadoBom.ACTIVO);
        bom = bomRepository.save(bom);
        detalleRepository.save(new BomDetalle(bom, pino, new BigDecimal("2"), BigDecimal.ZERO));
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        peggingRepository.deleteAll();
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        mpsRepository.deleteAll();
        // Otras clases del mismo contexto (MrpIntegrationTest) dejan pedidos, movimientos y saldos: apuntan a los artículos.
        pedidoRepository.deleteAll();
        movimientoRepository.deleteAll();
        stockRepository.deleteAll();
        detalleRepository.deleteAll();
        bomRepository.deleteAll();
        parametroRepository.deleteAll();
        articuloRepository.deleteAll();
    }

    private long ejecutar(String tipo) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/mrp/ejecutar")
                        .with(user(PLANIFICADOR).authorities(new SimpleGrantedAuthority("PERMISO_MRP_EJECUTAR")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"tipo\": \"" + tipo + "\"}"))
                .andExpect(status().isOk()).andReturn();
        TenantContext.setTenantId(1L);
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void laSimulacionMuestraCuantoCambianLasOrdenesContraLaOficial() throws Exception {
        WeekFields wf = WeekFields.ISO;
        LocalDate semana = LocalDate.now().with(wf.dayOfWeek(), 1).plusWeeks(2);
        PlanMaestroProduccion fila = mpsRepository.save(new PlanMaestroProduccion(1L, silla,
                semana.get(wf.weekOfWeekBasedYear()), semana.get(wf.weekBasedYear()), BigDecimal.TEN));
        long oficial = ejecutar("OFICIAL");
        fila.setCantidadMpsFinal(new BigDecimal("25"));
        mpsRepository.save(fila);
        long simulacion = ejecutar("SIMULACION");

        mockMvc.perform(get("/api/mrp/corridas/" + simulacion + "/comparar")
                        .with(user(PLANIFICADOR).authorities(new SimpleGrantedAuthority("PERMISO_MRP_CONSULTAR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corrida.tipo").value("SIMULACION"))
                .andExpect(jsonPath("$.contra.id").value(oficial))
                .andExpect(jsonPath("$.corrida.cantidadTotal").value(75.0))
                .andExpect(jsonPath("$.contra.cantidadTotal").value(30.0))
                .andExpect(jsonPath("$.diferencias[?(@.codigo == 'MP-PINO-SIM')].diferencia").value(30.0));

        mockMvc.perform(get("/api/mrp/corridas/" + oficial + "/comparar")
                        .with(user(PLANIFICADOR).authorities(new SimpleGrantedAuthority("PERMISO_MRP_CONSULTAR"))))
                .andExpect(status().isBadRequest());
    }
}
