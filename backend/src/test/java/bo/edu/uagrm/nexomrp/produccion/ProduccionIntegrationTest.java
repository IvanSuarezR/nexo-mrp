package bo.edu.uagrm.nexomrp.produccion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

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
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventario;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.OrigenMovimiento;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/** HU-30 a HU-33: crear, liberar con disponibilidad, cerrar con consumo real y anular. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProduccionIntegrationTest {

    private static final String JEFE = "jefe.produccion@nexo.test";

    @Autowired MockMvc mockMvc;
    @Autowired OrdenProduccionRepository ordenRepository;
    @Autowired ConsumoProduccionRepository consumoRepository;
    @Autowired MovimientoInventarioRepository movimientoRepository;
    @Autowired StockRepository stockRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired BomDetalleRepository bomDetalleRepository;
    @Autowired BomRepository bomRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired NotificacionRepository notificacionRepository;

    private Articulo mesa;
    private Articulo tabla;
    private Articulo tornillo;
    private Almacen materiales;
    private Almacen terminados;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        usuarioRepository.findByEmailIgnoreCase(JEFE).ifPresent(usuarioRepository::delete);
        usuarioRepository.save(new Usuario("Marco", "Jefe", JEFE, "hash"));

        UnidadMedida pieza = unidadRepository.save(new UnidadMedida("Pieza producción", "pzp"));
        mesa = articuloRepository.save(new Articulo(pieza, "PT-MESA-OP", "Mesa de comedor",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 5, BigDecimal.TEN));
        tabla = articuloRepository.save(new Articulo(pieza, "MP-TABLA-OP", "Tabla de pino",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 7, BigDecimal.ONE));
        tornillo = articuloRepository.save(new Articulo(pieza, "MP-TORN-OP", "Tornillo",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 3, BigDecimal.ONE));
        Bom bom = new Bom(mesa);
        bom.setEstado(EstadoBom.ACTIVO);
        bom = bomRepository.save(bom);
        // 4 tablas con 10 % de merma y 8 tornillos sin merma por mesa.
        bomDetalleRepository.save(new BomDetalle(bom, tabla, new BigDecimal("4"), new BigDecimal("10")));
        bomDetalleRepository.save(new BomDetalle(bom, tornillo, new BigDecimal("8"), BigDecimal.ZERO));

        materiales = almacenRepository.save(new Almacen("Materiales OP"));
        terminados = almacenRepository.save(new Almacen("Terminados OP"));
        stock(tabla, materiales, "30");
        stock(tornillo, materiales, "100");
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        consumoRepository.deleteAll();
        ordenRepository.deleteAll();
        movimientoRepository.deleteAll();
        stockRepository.deleteAll();
        parametroRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
    }

    private void stock(Articulo articulo, Almacen almacen, String cantidad) {
        Stock stock = new Stock(articulo, almacen);
        stock.setCantidadDisponible(new BigDecimal(cantidad));
        stockRepository.save(stock);
    }

    private static RequestPostProcessor jefe(String... permisos) {
        return user(JEFE).authorities(java.util.Arrays.stream(permisos)
                .map(p -> new org.springframework.security.core.authority.SimpleGrantedAuthority("PERMISO_PRODUCCION_" + p))
                .toList());
    }

    private long crearOrden(String cantidad) throws Exception {
        LocalDate hoy = LocalDate.now();
        MvcResult r = mockMvc.perform(post("/api/produccion/ordenes").with(jefe("CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"articuloId": %d, "cantidad": %s, "fechaInicio": "%s", "fechaEntrega": "%s",
                             "almacenComponentesId": %d, "almacenDestinoId": %d}
                            """.formatted(mesa.getId(), cantidad, hoy, hoy.plusDays(5), materiales.getId(),
                                terminados.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value(org.hamcrest.Matchers.startsWith("OP-")))
                .andExpect(jsonPath("$.estado").value("PLANIFICADA"))
                .andReturn();
        TenantContext.setTenantId(1L);
        return ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void sinComponentesSuficientesNoSeLiberaYDiceQueFalta() throws Exception {
        // 10 mesas piden 44 tablas (4 × 10 × 1,10) y solo hay 30.
        long id = crearOrden("10");

        mockMvc.perform(get("/api/produccion/ordenes/" + id + "/disponibilidad").with(jefe("CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completa").value(false))
                .andExpect(jsonPath("$.componentes[?(@.codigo == 'MP-TABLA-OP')].faltante").value(14.0));

        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/liberar").with(jefe("LIBERAR")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("MP-TABLA-OP (faltan 14 pzp)")));
    }

    @Test
    void cierreParcialYFinalMuevenComponentesYTerminadoConSuOrigen() throws Exception {
        long id = crearOrden("5");
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/liberar").with(jefe("LIBERAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("LIBERADA"));

        // Primer cierre: 2 mesas con el consumo teórico (8,8 tablas y 16 tornillos).
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/cierres").with(jefe("CERRAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidadProducida\": 2, \"definitivo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orden.estado").value("EN_PROCESO"))
                .andExpect(jsonPath("$.orden.cantidadPendiente").value(3.0));

        // Segundo cierre: 3 mesas, pero se usaron 14 tablas (la teórica es 13,2): merma real mayor.
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/cierres").with(jefe("CERRAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"cantidadProducida": 3, "definitivo": false,
                             "consumos": [{"articuloId": %d, "cantidadReal": 14}]}
                            """.formatted(tabla.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orden.estado").value("CERRADA"))
                .andExpect(jsonPath("$.consumos.length()").value(4));

        TenantContext.setTenantId(1L);
        assertThat(stockRepository.obtenerDisponible(tabla.getId(), materiales.getId()))
                .isEqualByComparingTo("7.2"); // 30 − 8,8 − 14
        assertThat(stockRepository.obtenerDisponible(tornillo.getId(), materiales.getId()))
                .isEqualByComparingTo("60");
        assertThat(stockRepository.obtenerDisponible(mesa.getId(), terminados.getId()))
                .isEqualByComparingTo("5");
        assertThat(movimientoRepository.findAll()).allSatisfy(m -> {
            assertThat(m.getOrigen()).isEqualTo(OrigenMovimiento.PRODUCCION);
            assertThat(m.getReferencia()).startsWith("OP-");
        }).extracting(MovimientoInventario::getMotivo).anyMatch(motivo -> motivo.startsWith("Producción terminada"));

        // HU-33: tablas con 10 % de merma teórica y real de (8,8 + 14 − 20) / 20 = 14 %.
        mockMvc.perform(get("/api/produccion/mermas").with(jefe("CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.componentes[0].codigo").value("MP-TABLA-OP"))
                .andExpect(jsonPath("$.componentes[0].mermaTeorica").value(10.0))
                .andExpect(jsonPath("$.componentes[0].mermaReal").value(14.0))
                .andExpect(jsonPath("$.componentes[0].ordenes").value(1));
    }

    @Test
    void siFaltaStockAlCerrarNoQuedaNadaAMedias() throws Exception {
        long id = crearOrden("5");
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/liberar").with(jefe("LIBERAR")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/cierres").with(jefe("CERRAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"cantidadProducida": 1, "definitivo": false,
                             "consumos": [{"articuloId": %d, "cantidadReal": 500}]}
                            """.formatted(tornillo.getId())))
                .andExpect(status().isConflict());

        TenantContext.setTenantId(1L);
        assertThat(movimientoRepository.count()).isZero();
        assertThat(consumoRepository.count()).isZero();
        assertThat(stockRepository.obtenerDisponible(tabla.getId(), materiales.getId())).isEqualByComparingTo("30");
        assertThat(ordenRepository.findById(id)).get().extracting(OrdenProduccion::getEstado)
                .isEqualTo(EstadoOrdenProduccion.LIBERADA);
    }

    @Test
    void anularPideMotivoYSoloSinProduccionYCadaAccionTieneSuPermiso() throws Exception {
        long id = crearOrden("2");

        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/liberar").with(jefe("CONSULTAR", "CREAR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/anular").with(jefe("CERRAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/anular").with(jefe("CERRAR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\": \"El cliente canceló\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"))
                .andExpect(jsonPath("$.motivoAnulacion").value("El cliente canceló"));
        mockMvc.perform(post("/api/produccion/ordenes/" + id + "/liberar").with(jefe("LIBERAR")))
                .andExpect(status().isConflict());
    }

    @Test
    void soloSeFabricanArticulosFabricadosConListaDeMateriales() throws Exception {
        LocalDate hoy = LocalDate.now();
        mockMvc.perform(post("/api/produccion/ordenes").with(jefe("CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"articuloId": %d, "cantidad": 3, "fechaInicio": "%s", "fechaEntrega": "%s",
                             "almacenComponentesId": %d, "almacenDestinoId": %d}
                            """.formatted(tabla.getId(), hoy, hoy, materiales.getId(), terminados.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Fabricado")));
        mockMvc.perform(post("/api/produccion/ordenes").with(jefe("CREAR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"articuloId": %d, "cantidad": 3, "fechaInicio": "%s", "fechaEntrega": "%s",
                             "almacenComponentesId": %d, "almacenDestinoId": %d}
                            """.formatted(mesa.getId(), hoy, hoy.minusDays(1), materiales.getId(), terminados.getId())))
                .andExpect(status().isBadRequest());
    }
}
