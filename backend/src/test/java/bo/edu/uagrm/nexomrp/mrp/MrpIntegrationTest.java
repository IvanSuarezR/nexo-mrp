package bo.edu.uagrm.nexomrp.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.PoliticaLote;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.ParametroSistema;
import bo.edu.uagrm.nexomrp.settings.ParametroSistemaRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MrpIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MrpCorridaRepository corridaRepository;

    @Autowired
    private MrpMatrizPeriodoRepository matrizRepository;

    @Autowired
    private OrdenPlanificadaMrpRepository ordenRepository;

    @Autowired
    private MensajeExcepcionMrpRepository excepcionRepository;

    @Autowired
    private MrpPeggingRepository peggingRepository;

    @Autowired
    private PedidoClienteRepository pedidoClienteRepository;

    @Autowired
    private PlanMaestroProduccionRepository mpsRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private BomDetalleRepository bomDetalleRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private AlmacenRepository almacenRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private ParametroSistemaRepository parametroSistemaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String tokenPlanificador;
    private String tokenSinPermiso;

    @BeforeEach
    void setUp() throws Exception {
        peggingRepository.deleteAll();
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        mpsRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        stockRepository.deleteAll();
        almacenRepository.deleteAll();
        articuloRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();

        // 1. Permisos requeridos
        Permiso mrpEjecutar = permisoRepository.save(new Permiso("MRP", "EJECUTAR"));
        Permiso mrpConsultar = permisoRepository.save(new Permiso("MRP", "CONSULTAR"));
        Permiso otrosConsultar = permisoRepository.save(new Permiso("INVENTARIO", "CONSULTAR"));

        // 2. Roles
        Rol rolPlanificador = new Rol("PLANIFICADOR");
        rolPlanificador.setPermisos(Set.of(mrpEjecutar, mrpConsultar));
        rolPlanificador = rolRepository.save(rolPlanificador);

        Rol rolOperador = new Rol("OPERADOR");
        rolOperador.setPermisos(Set.of(otrosConsultar));
        rolOperador = rolRepository.save(rolOperador);

        // 3. Usuarios
        Usuario planificador = new Usuario("Juan", "Planificador", "plan@nexomrp.com", passwordEncoder.encode("Pass123!"));
        planificador.setRoles(Set.of(rolPlanificador));
        usuarioRepository.save(planificador);

        Usuario operador = new Usuario("Pedro", "Operador", "oper@nexomrp.com", passwordEncoder.encode("Pass123!"));
        operador.setRoles(Set.of(rolOperador));
        usuarioRepository.save(operador);

        // 4. Obtener tokens JWT
        tokenPlanificador = obtenerToken("plan@nexomrp.com", "Pass123!");
        tokenSinPermiso = obtenerToken("oper@nexomrp.com", "Pass123!");
    }

    /**
     * El perfil de pruebas comparte una única base H2 en memoria entre clases: al terminar se
     * eliminan pegging, órdenes, corridas y pedidos para no romper el borrado de artículos de
     * otras clases de prueba.
     */
    @AfterEach
    void limpiarDatos() {
        peggingRepository.deleteAll();
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
    }

    private String obtenerToken(String email, String password) throws Exception {
        String jsonLogin = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonLogin))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void testFlujoCompletoCalculoMrpDeterminista() throws Exception {
        // Datos maestros: Unidad, Almacen
        UnidadMedida pza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        Almacen almacen = new Almacen("Almacen Principal");
        almacen.setActivo(true);
        almacen = almacenRepository.save(almacen);

        // Artículos: PT Mesa (lowLevel=0, FABRICADO, LT=7 días)
        Articulo ptMesa = new Articulo(pza, "PT-MESA", "Mesa Industrial 1.80m", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 7, BigDecimal.valueOf(100));
        ptMesa.setLowLevelCode(0);
        ptMesa = articuloRepository.save(ptMesa);

        // Artículos: MP Tabla (lowLevel=1, COMPRADO, LT=14 días)
        Articulo mpTabla = new Articulo(pza, "MP-TABLA", "Tabla de Roble 2x4", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 14, BigDecimal.valueOf(400));
        mpTabla.setLowLevelCode(1);
        mpTabla = articuloRepository.save(mpTabla);

        // Parámetros de planificación:
        // PT: SS=5, Politica=LOTE_A_LOTE
        ParametroPlanificacion planPt = new ParametroPlanificacion(ptMesa);
        planPt.setStockSeguridad(BigDecimal.valueOf(5));
        planPt.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
        parametroPlanificacionRepository.save(planPt);

        // MP: SS=10, Politica=CANTIDAD_FIJA, min=50, mult=25
        ParametroPlanificacion planMp = new ParametroPlanificacion(mpTabla);
        planMp.setStockSeguridad(BigDecimal.valueOf(10));
        planMp.setPoliticaLote(PoliticaLote.CANTIDAD_FIJA);
        planMp.setLoteMinimo(BigDecimal.valueOf(50));
        planMp.setLoteMultiplo(BigDecimal.valueOf(25));
        parametroPlanificacionRepository.save(planMp);

        // BOM: 1 Mesa requiere 4 Tablas (merma 0%)
        Bom bomMesa = new Bom(ptMesa);
        bomMesa.setEstado(EstadoBom.ACTIVO);
        bomMesa = bomRepository.save(bomMesa);
        bomDetalleRepository.save(new BomDetalle(bomMesa, mpTabla, BigDecimal.valueOf(4), BigDecimal.ZERO));

        // Stocks iniciales:
        // PT Mesa = 10 unidades
        Stock s1 = new Stock(ptMesa, almacen);
        s1.setCantidadDisponible(BigDecimal.valueOf(10));
        stockRepository.save(s1);

        // MP Tabla = 20 unidades
        Stock s2 = new Stock(mpTabla, almacen);
        s2.setCantidadDisponible(BigDecimal.valueOf(20));
        stockRepository.save(s2);

        // Demanda MPS: en la semana siguiente (semana 1 del horizonte) se requieren 30 Mesas
        LocalDate hoy = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSiguiente = hoy.with(wf.dayOfWeek(), 1).plusWeeks(1);
        int semanaMps = lunesSiguiente.get(wf.weekOfWeekBasedYear());
        int anioMps = lunesSiguiente.get(wf.weekBasedYear());

        mpsRepository.save(new PlanMaestroProduccion(1L, ptMesa, semanaMps, anioMps, BigDecimal.valueOf(30)));

        // Ejecutar MRP: POST /api/mrp/ejecutar
        String requestBody = """
                {
                    "codigo": "MRP-TEST-W01",
                    "tipo": "OFICIAL",
                    "observaciones": "Ejecución de prueba unitaria de integración"
                }
                """;

        MvcResult resultCorrida = mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("MRP-TEST-W01"))
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andExpect(jsonPath("$.totalArticulosProcesados").value(2))
                .andReturn();

        Number corridaIdNum = JsonPath.read(resultCorrida.getResponse().getContentAsString(), "$.id");
        Long corridaId = corridaIdNum.longValue();

        // 1. Consultar listado de corridas: GET /api/mrp/corridas
        mockMvc.perform(get("/api/mrp/corridas")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(corridaId))
                .andExpect(jsonPath("$[0].codigo").value("MRP-TEST-W01"));

        // 2. Consultar matriz de PT Mesa: GET /api/mrp/corridas/{id}/matriz?articuloId={ptId}
        MvcResult resultMatrizPt = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/matriz?articuloId=" + ptMesa.getId())
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Integer> semanasPt = JsonPath.read(resultMatrizPt.getResponse().getContentAsString(), "$[*].periodoSemana");
        assertEquals(12, semanasPt.size());

        // En la semana donde está la demanda:
        // NB = 30, IP_0 = 10, SS = 5 -> Déficit = 30 + 5 - 10 = 25 -> NN = 25 -> ROP = 25
        List<Double> nnPt = JsonPath.read(resultMatrizPt.getResponse().getContentAsString(), "$[*].necesidadesNetas");
        boolean encontradoNN = nnPt.stream().anyMatch(val -> Math.abs(val - 25.0) < 0.001);
        assertTrue(encontradoNN, "PT Mesa debe presentar una Necesidad Neta de 25.00 unidades");

        // 3. Consultar matriz de MP Tabla: GET /api/mrp/corridas/{id}/matriz?articuloId={mpId}
        MvcResult resultMatrizMp = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/matriz?articuloId=" + mpTabla.getId())
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        // Para MP Tabla, la necesidad bruta debe ser producto de la explosión del BOM (25 x 4 = 100)
        List<Double> nbMp = JsonPath.read(resultMatrizMp.getResponse().getContentAsString(), "$[*].necesidadesBrutas");
        boolean encontradoNBMp = nbMp.stream().anyMatch(val -> Math.abs(val - 100.0) < 0.001);
        assertTrue(encontradoNBMp, "MP Tabla debe tener Necesidad Bruta derivada del BOM de 100.00 unidades");

        // 4. Consultar órdenes planificadas: GET /api/mrp/corridas/{id}/ordenes
        MvcResult resultOrdenes = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/ordenes")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<String> tiposOrden = JsonPath.read(resultOrdenes.getResponse().getContentAsString(), "$[*].tipoOrden");
        assertTrue(tiposOrden.contains("PRODUCCION"), "Debe existir orden planificada de PRODUCCION para la mesa");
        assertTrue(tiposOrden.contains("COMPRA"), "Debe existir orden planificada de COMPRA para la tabla");

        // 5. Filtro por tipo de orden: GET /api/mrp/corridas/{id}/ordenes?tipo=PRODUCCION
        mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/ordenes?tipo=PRODUCCION")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].tipoOrden").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("PRODUCCION"))));
    }

    @Test
    void testMatrizOrdenaPorAnioYSemanaYFiltraPorArticulo() {
        UnidadMedida pza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        Articulo articulo = articuloRepository.save(new Articulo(pza, "PT-MATRIZ", "Artículo matriz",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO));
        Articulo otroArticulo = articuloRepository.save(new Articulo(pza, "PT-MATRIZ-2", "Otro artículo",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO));
        MrpCorrida corrida = corridaRepository.save(new MrpCorrida(
                1L, "MRP-MATRIZ-ORDEN", TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, null));

        matrizRepository.saveAll(List.of(
                new MrpMatrizPeriodo(corrida, articulo, 1, 2027),
                new MrpMatrizPeriodo(corrida, articulo, 52, 2026),
                new MrpMatrizPeriodo(corrida, articulo, 2, 2027),
                new MrpMatrizPeriodo(corrida, otroArticulo, 51, 2026)));

        List<MrpMatrizPeriodo> filtrada =
                matrizRepository.findByCorridaIdAndArticuloIdWithArticulo(corrida.getId(), articulo.getId());
        assertEquals(List.of("2026-52", "2027-1", "2027-2"),
                filtrada.stream().map(m -> m.getAnio() + "-" + m.getPeriodoSemana()).toList());

        List<MrpMatrizPeriodo> completa = matrizRepository.findByCorridaIdWithArticulo(corrida.getId());
        assertEquals(List.of(
                        articulo.getId() + "-2026-52",
                        articulo.getId() + "-2027-1",
                        articulo.getId() + "-2027-2",
                        otroArticulo.getId() + "-2026-51"),
                completa.stream()
                        .map(m -> m.getArticulo().getId() + "-" + m.getAnio() + "-" + m.getPeriodoSemana())
                        .toList());
    }

    @Test
    void testExcepcionesDetectanAdelantoYAumentoYPermitenFiltrarPorTipoYSeveridad() throws Exception {
        LocalDate fechaRequerida = lunesProximaSemana();
        Articulo articulo = crearArticuloConDemanda("PT-EXC-AVANCE", BigDecimal.valueOf(30), fechaRequerida, 0);
        MrpCorrida anterior = crearCorridaAnterior(1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-1");
        ordenRepository.save(new OrdenPlanificadaMrp(
                        anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(20),
                        fechaRequerida, fechaRequerida.plusDays(2), fechaRequerida.get(WeekFields.ISO.weekOfWeekBasedYear())));

        Long corridaId = ejecutarCorrida("MRP-EXC-ADVANCE");
        String response = consultarExcepciones(corridaId, null, null);
        List<String> tipos = JsonPath.read(response, "$[*].tipoExcepcion");
        List<String> severidades = JsonPath.read(response, "$[*].severidad");

        assertTrue(tipos.contains("ORDEN_ADELANTADA"));
        assertTrue(tipos.contains("AUMENTO_CANTIDAD"));
        assertTrue(severidades.contains("INFORMATIVA"));
        assertTrue(severidades.contains("ADVERTENCIA"));
        List<?> cantidadFiltrada =
                JsonPath.read(consultarExcepciones(corridaId, "AUMENTO_CANTIDAD", "ADVERTENCIA"), "$");
        List<?> severidadFiltrada = JsonPath.read(consultarExcepciones(corridaId, null, "CRITICA"), "$");
        assertEquals(1, cantidadFiltrada.size());
        assertEquals(0, severidadFiltrada.size());
    }

    @Test
    void testExcepcionesDetectanRetrasoYDisminucionDeCantidad() throws Exception {
        LocalDate fechaRequerida = lunesProximaSemana();
        Articulo articulo = crearArticuloConDemanda("PT-EXC-RETRASO", BigDecimal.valueOf(30), fechaRequerida, 0);
        MrpCorrida anterior = crearCorridaAnterior(1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-2");
        ordenRepository.save(new OrdenPlanificadaMrp(
                        anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(40),
                        fechaRequerida, fechaRequerida.minusDays(2), fechaRequerida.get(WeekFields.ISO.weekOfWeekBasedYear())));

        Long corridaId = ejecutarCorrida("MRP-EXC-DECREASE");
        String response = consultarExcepciones(corridaId, null, null);
        List<String> tipos = JsonPath.read(response, "$[*].tipoExcepcion");
        List<String> severidades = JsonPath.read(response, "$[*].severidad");

        assertTrue(tipos.contains("ORDEN_RETRASADA"));
        assertTrue(tipos.contains("DISMINUCION_CANTIDAD"));
        assertEquals(2, severidades.stream().filter("ADVERTENCIA"::equals).count());
    }

    @Test
    void testCambioDePeriodoGeneraCancelacionSinExcepcionParaLaOrdenNueva() throws Exception {
        LocalDate periodoActual = lunesProximaSemana();
        Articulo articulo = crearArticuloConDemanda("PT-EXC-PERIODO", BigDecimal.valueOf(15), periodoActual.plusWeeks(1), 0);
        MrpCorrida anterior = crearCorridaAnterior(1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-3");
        ordenRepository.save(new OrdenPlanificadaMrp(
                        anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(15),
                        periodoActual, periodoActual, periodoActual.get(WeekFields.ISO.weekOfWeekBasedYear())));

        Long corridaId = ejecutarCorrida("MRP-EXC-PERIOD");
        String response = consultarExcepciones(corridaId, null, null);
        List<String> tipos = JsonPath.read(response, "$[*].tipoExcepcion");

        assertEquals(List.of("ORDEN_CANCELADA"), tipos);
        assertEquals(SeveridadExcepcionMrp.CRITICA,
                        excepcionRepository.findByCorridaIdAndFilters(corridaId, null, SeveridadExcepcionMrp.CRITICA)
                                .get(0).getSeveridad());
    }

    @Test
    void testPrimeraCorridaYSinCambiosNoGeneranExcepcionesComparativas() throws Exception {
        crearArticuloConDemanda("PT-EXC-SIN-CAMBIO", BigDecimal.valueOf(12), lunesProximaSemana(), 0);

        Long primeraCorridaId = ejecutarCorrida("MRP-EXC-FIRST");
        List<?> primeraCorridaExcepciones = JsonPath.read(consultarExcepciones(primeraCorridaId, null, null), "$");
        assertEquals(0, primeraCorridaExcepciones.size());

        Long segundaCorridaId = ejecutarCorrida("MRP-EXC-UNCHANGED");
        List<?> segundaCorridaExcepciones = JsonPath.read(consultarExcepciones(segundaCorridaId, null, null), "$");
        assertEquals(0, segundaCorridaExcepciones.size());
    }

    @Test
    void testExcluyeSimulacionesCorridasIncompletasYOtrosTenantsDeLaComparacion() throws Exception {
        LocalDate fechaRequerida = lunesProximaSemana();
        TenantContext.setTenantId(1L);
        Articulo articulo;
        try {
            articulo = crearArticuloConDemanda("PT-EXC-TENANT", BigDecimal.valueOf(12), fechaRequerida, 0);
        } finally {
            TenantContext.clear();
        }

        Long corridaBaseId = ejecutarCorrida("MRP-EXC-TENANT-BASELINE");
        TenantContext.setTenantId(1L);
        try {
            MrpCorrida corridaBase = corridaRepository.findById(corridaBaseId).orElseThrow();
            corridaBase.setFechaEjecucion(Instant.now().minusSeconds(120));
            corridaRepository.save(corridaBase);
            assertEquals(1L, ordenRepository.countByCorridaId(corridaBaseId));
        } finally {
            TenantContext.clear();
        }

        Long corridaOtroTenantId = null;
        Long articuloOtroTenantId = null;
        Long ordenOtroTenantId = null;
        try {
            for (Object[] contexto : List.of(
                            new Object[] { 1L, TipoCorrida.SIMULACION, EstadoCorrida.COMPLETADA, "SIM" },
                            new Object[] { 1L, TipoCorrida.OFICIAL, EstadoCorrida.FALLIDA, "FAILED" },
                            new Object[] { 1L, TipoCorrida.OFICIAL, EstadoCorrida.EN_PROCESO, "RUNNING" },
                            new Object[] { 2L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "OTHER-TENANT" })) {
                Long empresaId = (Long) contexto[0];
                TipoCorrida tipo = (TipoCorrida) contexto[1];
                EstadoCorrida estado = (EstadoCorrida) contexto[2];
                String codigo = (String) contexto[3];
                TenantContext.setTenantId(empresaId);
                try {
                    Articulo articuloCorrida = articulo;
                    if (empresaId == 2L) {
                        UnidadMedida unidad = unidadMedidaRepository.findAll().get(0);
                        Articulo articuloOtroTenant = new Articulo(
                                2L, unidad, "PT-EXC-OTHER-TENANT", "Artículo de otra empresa",
                                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO);
                        articuloOtroTenant.setLowLevelCode(0);
                        articuloCorrida = articuloRepository.save(articuloOtroTenant);
                        articuloOtroTenantId = articuloCorrida.getId();
                    }

                    MrpCorrida corridaNoComparable =
                            crearCorridaAnterior(empresaId, tipo, estado, "MRP-EXC-" + codigo);
                    if (empresaId == 2L) {
                        corridaOtroTenantId = corridaNoComparable.getId();
                    }
                    BigDecimal cantidad = empresaId == 1L ? BigDecimal.valueOf(12) : BigDecimal.valueOf(99);
                    LocalDate fechaLiberacion = empresaId == 1L ? fechaRequerida : fechaRequerida.minusDays(5);
                    OrdenPlanificadaMrp orden = ordenRepository.save(new OrdenPlanificadaMrp(
                            corridaNoComparable, empresaId, articuloCorrida, TipoOrdenMrp.PRODUCCION, cantidad,
                            fechaRequerida, fechaLiberacion,
                            fechaRequerida.get(WeekFields.ISO.weekOfWeekBasedYear())));
                    if (empresaId == 2L) {
                        ordenOtroTenantId = orden.getId();
                    }
                } finally {
                    TenantContext.clear();
                }
            }

            TenantContext.setTenantId(2L);
            try {
                assertEquals(1L, ordenRepository.countByCorridaId(corridaOtroTenantId));
            } finally {
                TenantContext.clear();
            }

            Long corridaId = ejecutarCorrida("MRP-EXC-SCOPE");
            assertEquals(1L, ordenRepository.countByCorridaId(corridaId));
            List<?> excepciones = JsonPath.read(consultarExcepciones(corridaId, null, null), "$");
            assertEquals(0, excepciones.size());
        } finally {
            if (ordenOtroTenantId != null || corridaOtroTenantId != null || articuloOtroTenantId != null) {
                TenantContext.setTenantId(2L);
                try {
                    if (ordenOtroTenantId != null) {
                        ordenRepository.deleteById(ordenOtroTenantId);
                    }
                    if (corridaOtroTenantId != null) {
                        corridaRepository.deleteById(corridaOtroTenantId);
                    }
                    if (articuloOtroTenantId != null) {
                        articuloRepository.deleteById(articuloOtroTenantId);
                    }
                } finally {
                    TenantContext.clear();
                }
            }
        }
    }

    @Test
    void testLeadTimeVencidoConservaTipoYSeveridadCritica() throws Exception {
        crearArticuloConDemanda("PT-EXC-LEAD-TIME", BigDecimal.valueOf(8), lunesProximaSemana(), 30);

        Long corridaId = ejecutarCorrida("MRP-EXC-LEAD");
        String response = consultarExcepciones(corridaId, "LEAD_TIME_VENCIDO", "CRITICA");

        assertEquals(List.of("LEAD_TIME_VENCIDO"), JsonPath.read(response, "$[*].tipoExcepcion"));
        assertEquals(List.of("CRITICA"), JsonPath.read(response, "$[*].severidad"));
    }

    @Test
    void testConsultarExcepcionesRepetidamenteNoCreaNiModificaMensajes() throws Exception {
        LocalDate fechaRequerida = lunesProximaSemana();
        Articulo articulo = crearArticuloConDemanda("PT-EXC-IDEMPOTENTE", BigDecimal.valueOf(30), fechaRequerida, 0);
        MrpCorrida anterior = crearCorridaAnterior(1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-IDEMP");
        ordenRepository.save(new OrdenPlanificadaMrp(
                anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(20),
                fechaRequerida, fechaRequerida, fechaRequerida.get(WeekFields.ISO.weekOfWeekBasedYear())));

        Long corridaId = ejecutarCorrida("MRP-EXC-IDEMP");
        List<MensajeExcepcionMrp> persistidasAntes =
                excepcionRepository.findByCorridaIdAndFilters(corridaId, null, null);
        assertFalse(persistidasAntes.isEmpty());
        List<String> estadoAntes = persistidasAntes.stream()
                .map(excepcion -> excepcion.getId() + "|" + excepcion.getTipoExcepcion() + "|"
                        + excepcion.getSeveridad() + "|" + excepcion.getDescripcion() + "|"
                        + excepcion.getFechaGeneracion() + "|" + excepcion.isResuelto())
                .toList();

        consultarExcepciones(corridaId, null, null);
        consultarExcepciones(corridaId, null, null);

        List<MensajeExcepcionMrp> persistidasDespues =
                excepcionRepository.findByCorridaIdAndFilters(corridaId, null, null);
        List<String> estadoDespues = persistidasDespues.stream()
                .map(excepcion -> excepcion.getId() + "|" + excepcion.getTipoExcepcion() + "|"
                        + excepcion.getSeveridad() + "|" + excepcion.getDescripcion() + "|"
                        + excepcion.getFechaGeneracion() + "|" + excepcion.isResuelto())
                .toList();
        assertEquals(estadoAntes, estadoDespues);
    }

    @Test
    void testComparacionRespetaElCruceDelAnioIso() throws Exception {
        LocalDate lunesActual = LocalDate.now().with(WeekFields.ISO.dayOfWeek(), 1);
        int siguienteAnioIso = lunesActual.get(WeekFields.ISO.weekBasedYear()) + 1;
        LocalDate primerLunesIso = LocalDate.of(siguienteAnioIso, 1, 4)
                .with(WeekFields.ISO.dayOfWeek(), 1);
        int horizonte = Math.toIntExact(Math.max(
                12,
                ChronoUnit.WEEKS.between(lunesActual, primerLunesIso) + 1));

        Optional<ParametroSistema> configuracionExistente = parametroSistemaRepository.findCurrentConfig();
        ParametroSistema configuracion = configuracionExistente
                .orElseGet(() -> parametroSistemaRepository.save(new ParametroSistema(12, "SEMANA", "BOB")));
        int horizonteOriginal = configuracion.getHorizonteSemanas();
        configuracion.setHorizonteSemanas(horizonte);
        parametroSistemaRepository.save(configuracion);

        try {
            Articulo articulo = crearArticuloConDemanda(
                    "PT-EXC-ISO-CROSS", BigDecimal.valueOf(10), primerLunesIso, 0);
            MrpCorrida anterior = crearCorridaAnterior(
                    1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-ISO");
            LocalDate ultimaSemanaAnterior = primerLunesIso.minusWeeks(1);
            ordenRepository.save(new OrdenPlanificadaMrp(
                    anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(10),
                    ultimaSemanaAnterior, ultimaSemanaAnterior,
                    ultimaSemanaAnterior.get(WeekFields.ISO.weekOfWeekBasedYear())));

            Long corridaId = ejecutarCorrida("MRP-EXC-ISO-CROSS");
            List<String> tipos = JsonPath.read(consultarExcepciones(corridaId, null, null), "$[*].tipoExcepcion");

            assertEquals(List.of("ORDEN_CANCELADA"), tipos);
            assertEquals(siguienteAnioIso,
                    primerLunesIso.get(WeekFields.ISO.weekBasedYear()));
            assertEquals(siguienteAnioIso - 1,
                    ultimaSemanaAnterior.get(WeekFields.ISO.weekBasedYear()));
        } finally {
            if (configuracionExistente.isPresent()) {
                configuracion.setHorizonteSemanas(horizonteOriginal);
                parametroSistemaRepository.save(configuracion);
            } else {
                parametroSistemaRepository.delete(configuracion);
            }
        }
    }

    @Test
    void testClavesLogicasDuplicadasSeOmitenSinEmparejarPorPosicion() throws Exception {
        LocalDate fechaRequerida = lunesProximaSemana();
        Articulo articulo = crearArticuloConDemanda("PT-EXC-CLAVE-DUP", BigDecimal.valueOf(30), fechaRequerida, 0);
        MrpCorrida anterior = crearCorridaAnterior(
                1L, TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, "MRP-EXC-ANT-DUP");
        for (int i = 0; i < 2; i++) {
            ordenRepository.save(new OrdenPlanificadaMrp(
                    anterior, 1L, articulo, TipoOrdenMrp.PRODUCCION, BigDecimal.valueOf(10 + i),
                    fechaRequerida, fechaRequerida, fechaRequerida.get(WeekFields.ISO.weekOfWeekBasedYear())));
        }

        Long corridaId = ejecutarCorrida("MRP-EXC-DUPLICATE-KEY");
        List<?> excepciones = JsonPath.read(consultarExcepciones(corridaId, null, null), "$");

        assertTrue(excepciones.isEmpty(),
                "Una clave repetida en la corrida anterior es ambigua y no debe producir comparaciones adivinadas");
    }

    @Test
    void actualizaExcepcionesLeadTimeHistoricasSinModificarOtrasYDeFormaIdempotente() {
        UnidadMedida unidad = unidadMedidaRepository.save(new UnidadMedida("Unidad severidad", "USEV"));
        Articulo articulo = articuloRepository.save(new Articulo(
                unidad, "ART-SEVERIDAD-HIST", "Artículo severidad histórica",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, BigDecimal.ZERO));
        excepcionRepository.saveAll(List.of(
                new MensajeExcepcionMrp(1L, null, articulo, "LEAD_TIME_VENCIDO",
                        SeveridadExcepcionMrp.ADVERTENCIA, "Excepción histórica de lead time"),
                new MensajeExcepcionMrp(1L, null, articulo, "CAMBIO_CANTIDAD",
                        SeveridadExcepcionMrp.ADVERTENCIA, "Otra excepción histórica"),
                new MensajeExcepcionMrp(1L, null, articulo, "LEAD_TIME_VENCIDO",
                        SeveridadExcepcionMrp.CRITICA, "Lead time ya actualizado")));

        MrpLocalSeverityInitializer initializer = new MrpLocalSeverityInitializer(jdbcTemplate);
        DefaultApplicationArguments args = new DefaultApplicationArguments(new String[0]);
        initializer.run(args);

        List<MensajeExcepcionMrp> mensajes = excepcionRepository.findAll();
        assertEquals(SeveridadExcepcionMrp.CRITICA,
                severidadDe(mensajes, "Excepción histórica de lead time"));
        assertEquals(SeveridadExcepcionMrp.ADVERTENCIA,
                severidadDe(mensajes, "Otra excepción histórica"));
        assertEquals(SeveridadExcepcionMrp.CRITICA,
                severidadDe(mensajes, "Lead time ya actualizado"));

        initializer.run(args);

        assertEquals(3, excepcionRepository.count());
        assertEquals(SeveridadExcepcionMrp.CRITICA,
                severidadDe(excepcionRepository.findAll(), "Excepción histórica de lead time"));
        assertEquals(SeveridadExcepcionMrp.ADVERTENCIA,
                severidadDe(excepcionRepository.findAll(), "Otra excepción histórica"));

        assertEquals(1, jdbcTemplate.update(
                "UPDATE mensaje_excepcion_mrp SET severidad = 'NO_VALIDA' WHERE descripcion = ?",
                "Otra excepción histórica"));
        assertEquals("NO_VALIDA", jdbcTemplate.queryForObject(
                "SELECT severidad FROM mensaje_excepcion_mrp WHERE descripcion = ?",
                String.class, "Otra excepción histórica"));
        jdbcTemplate.update(
                "UPDATE mensaje_excepcion_mrp SET severidad = 'ADVERTENCIA' WHERE descripcion = ?",
                "Otra excepción histórica");
    }

    private SeveridadExcepcionMrp severidadDe(List<MensajeExcepcionMrp> mensajes, String descripcion) {
        return mensajes.stream()
                .filter(mensaje -> descripcion.equals(mensaje.getDescripcion()))
                .findFirst()
                .orElseThrow()
                .getSeveridad();
    }

    private Articulo crearArticuloConDemanda(String codigo, BigDecimal demanda, LocalDate fechaRequerida, int leadTime) {
        UnidadMedida pza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        Articulo articulo = new Articulo(pza, codigo, "Artículo " + codigo,
                        TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, leadTime, BigDecimal.ZERO);
        articulo.setLowLevelCode(0);
        articulo = articuloRepository.save(articulo);

        ParametroPlanificacion plan = new ParametroPlanificacion(articulo);
        plan.setStockSeguridad(BigDecimal.ZERO);
        plan.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
        parametroPlanificacionRepository.save(plan);

        WeekFields iso = WeekFields.ISO;
        mpsRepository.save(new PlanMaestroProduccion(1L, articulo,
                        fechaRequerida.get(iso.weekOfWeekBasedYear()),
                        fechaRequerida.get(iso.weekBasedYear()), demanda));
        return articulo;
    }

    private MrpCorrida crearCorridaAnterior(Long empresaId, TipoCorrida tipo, EstadoCorrida estado, String codigo) {
        MrpCorrida corrida = new MrpCorrida(empresaId, codigo, tipo, estado, null);
        corrida.setFechaEjecucion(Instant.now().minusSeconds(60));
        return corridaRepository.save(corrida);
    }

    private LocalDate lunesProximaSemana() {
        return LocalDate.now().with(WeekFields.ISO.dayOfWeek(), 1).plusWeeks(1);
    }

    private Long ejecutarCorrida(String codigo) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/mrp/ejecutar")
                                .header("Authorization", "Bearer " + tokenPlanificador)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"codigo\":\"" + codigo + "\",\"tipo\":\"OFICIAL\"}"))
                        .andExpect(status().isOk())
                        .andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private String consultarExcepciones(Long corridaId, String tipo, String severidad) throws Exception {
        StringBuilder url = new StringBuilder("/api/mrp/corridas/").append(corridaId).append("/excepciones");
        if (tipo != null || severidad != null) {
            url.append('?');
            if (tipo != null) {
                        url.append("tipo=").append(tipo);
            }
            if (tipo != null && severidad != null) {
                        url.append('&');
            }
            if (severidad != null) {
                        url.append("severidad=").append(severidad);
            }
        }
        return mockMvc.perform(get(url.toString())
                                .header("Authorization", "Bearer " + tokenPlanificador))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
    }

    @Test
    void testPeggingRastreaElPedidoDeOrigenHastaLosComponentes() throws Exception {
        UnidadMedida pza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        Almacen almacen = almacenRepository.save(new Almacen("Almacen Principal"));

        Articulo ptMesa = new Articulo(pza, "PT-MESA", "Mesa Industrial 1.80m",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 7, BigDecimal.valueOf(100));
        ptMesa.setLowLevelCode(0);
        ptMesa = articuloRepository.save(ptMesa);

        Articulo mpTabla = new Articulo(pza, "MP-TABLA", "Tabla de Roble 2x4",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 14, BigDecimal.valueOf(400));
        mpTabla.setLowLevelCode(1);
        mpTabla = articuloRepository.save(mpTabla);
        Long ptMesaId = ptMesa.getId();
        Long mpTablaId = mpTabla.getId();

        ParametroPlanificacion planPt = new ParametroPlanificacion(ptMesa);
        planPt.setStockSeguridad(BigDecimal.valueOf(5));
        planPt.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
        parametroPlanificacionRepository.save(planPt);

        ParametroPlanificacion planMp = new ParametroPlanificacion(mpTabla);
        planMp.setStockSeguridad(BigDecimal.valueOf(10));
        planMp.setPoliticaLote(PoliticaLote.CANTIDAD_FIJA);
        planMp.setLoteMinimo(BigDecimal.valueOf(50));
        planMp.setLoteMultiplo(BigDecimal.valueOf(25));
        parametroPlanificacionRepository.save(planMp);

        Bom bomMesa = new Bom(ptMesa);
        bomMesa.setEstado(EstadoBom.ACTIVO);
        bomMesa = bomRepository.save(bomMesa);
        bomDetalleRepository.save(new BomDetalle(bomMesa, mpTabla, BigDecimal.valueOf(4), BigDecimal.ZERO));

        Stock stockPt = new Stock(ptMesa, almacen);
        stockPt.setCantidadDisponible(BigDecimal.valueOf(10));
        stockRepository.save(stockPt);
        Stock stockMp = new Stock(mpTabla, almacen);
        stockMp.setCantidadDisponible(BigDecimal.valueOf(20));
        stockRepository.save(stockMp);

        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSiguiente = LocalDate.now().with(wf.dayOfWeek(), 1).plusWeeks(1);
        int semanaMps = lunesSiguiente.get(wf.weekOfWeekBasedYear());
        int anioMps = lunesSiguiente.get(wf.weekBasedYear());

        mpsRepository.save(new PlanMaestroProduccion(1L, ptMesa, semanaMps, anioMps, BigDecimal.valueOf(30)));

        // Pedido firme de cliente que origina la demanda del producto terminado.
        PedidoCliente pedido = new PedidoCliente("PED-PEGGING", "Cliente Demo", lunesSiguiente);
        pedido.setIdEmpresa(1L);
        pedido.setEstado(EstadoPedido.CONFIRMADO);
        pedido.addDetalle(new PedidoClienteDetalle(ptMesa, BigDecimal.valueOf(30)));
        pedido = pedidoClienteRepository.save(pedido);
        Long pedidoId = pedido.getId();

        MvcResult resultCorrida = mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"MRP-PEGGING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COMPLETADA"))
                .andReturn();
        Long corridaId = ((Number) JsonPath.read(resultCorrida.getResponse().getContentAsString(), "$.id")).longValue();

        MvcResult resultPegging = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/pegging")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Integer> articulos = JsonPath.read(resultPegging.getResponse().getContentAsString(), "$[*].articuloId");
        assertTrue(articulos.contains(ptMesaId.intValue()), "El pegging debe incluir el producto terminado");
        assertTrue(articulos.contains(mpTablaId.intValue()), "El pegging debe incluir el componente");

        List<Integer> pedidos = JsonPath.read(resultPegging.getResponse().getContentAsString(), "$[*].pedidoOrigenId");
        assertTrue(pedidos.stream().filter(id -> id != null)
                .allMatch(id -> id.equals(pedidoId.intValue())), "Todo origen debe apuntar al pedido firme");

        List<Integer> padres = JsonPath.read(resultPegging.getResponse().getContentAsString(), "$[*].articuloPadreId");
        assertTrue(padres.stream().filter(id -> id != null)
                .anyMatch(id -> id.equals(ptMesaId.intValue())), "El componente debe tener a la mesa como padre");

        // Filtro por artículo: solo filas del componente.
        mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/pegging?articuloId=" + mpTablaId)
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].articuloId").value(mpTablaId))
                .andExpect(jsonPath("$[0].articuloPadreId").value(ptMesaId))
                .andExpect(jsonPath("$[0].pedidoOrigenId").value(pedidoId));
    }

    @Test
    void testRestriccionesDeSeguridadEndpointsMrp() throws Exception {
        // Petición anónima -> 401 Unauthorized
        mockMvc.perform(get("/api/mrp/corridas"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/mrp/ejecutar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        // Petición con usuario sin permiso PERMISO_MRP_EJECUTAR -> 403 Forbidden
        mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenSinPermiso)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        // Petición con usuario sin permiso PERMISO_MRP_CONSULTAR -> 403 Forbidden
        mockMvc.perform(get("/api/mrp/corridas")
                        .header("Authorization", "Bearer " + tokenSinPermiso))
                .andExpect(status().isForbidden());
    }
}
