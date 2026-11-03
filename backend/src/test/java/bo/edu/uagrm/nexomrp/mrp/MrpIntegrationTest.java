package bo.edu.uagrm.nexomrp.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
import bo.edu.uagrm.nexomrp.notification.TipoNotificacion;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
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
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String tokenPlanificador;
    private String tokenSinPermiso;
    private String tokenSoloReportes;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        notificacionRepository.deleteAll();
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
        Permiso reportesConsultar = permisoRepository.save(new Permiso("REPORTES", "CONSULTAR"));

        // 2. Roles
        Rol rolPlanificador = new Rol("PLANIFICADOR");
        rolPlanificador.setPermisos(Set.of(mrpEjecutar, mrpConsultar));
        rolPlanificador = rolRepository.save(rolPlanificador);

        Rol rolOperador = new Rol("OPERADOR");
        rolOperador.setPermisos(Set.of(otrosConsultar));
        rolOperador = rolRepository.save(rolOperador);

        Rol rolAuditor = new Rol("AUDITOR");
        rolAuditor.setPermisos(Set.of(reportesConsultar));
        rolAuditor = rolRepository.save(rolAuditor);

        // 3. Usuarios
        Usuario planificador = new Usuario("Juan", "Planificador", "plan@nexomrp.com", passwordEncoder.encode("Pass123!"));
        planificador.setRoles(Set.of(rolPlanificador));
        usuarioRepository.save(planificador);

        Usuario operador = new Usuario("Pedro", "Operador", "oper@nexomrp.com", passwordEncoder.encode("Pass123!"));
        operador.setRoles(Set.of(rolOperador));
        usuarioRepository.save(operador);

        Usuario auditor = new Usuario("Ana", "Auditora", "audit@nexomrp.com", passwordEncoder.encode("Pass123!"));
        auditor.setRoles(Set.of(rolAuditor));
        usuarioRepository.save(auditor);

        // 4. Obtener tokens JWT
        tokenPlanificador = obtenerToken("plan@nexomrp.com", "Pass123!");
        tokenSinPermiso = obtenerToken("oper@nexomrp.com", "Pass123!");
        tokenSoloReportes = obtenerToken("audit@nexomrp.com", "Pass123!");
        TenantContext.setTenantId(1L);
    }

    /**
     * El perfil de pruebas comparte una única base H2 en memoria entre clases: al terminar se
     * eliminan notificaciones, pegging, órdenes, corridas y pedidos para no romper el borrado de artículos de
     * otras clases de prueba.
     */
    @AfterEach
    void limpiarDatos() {
        TenantContext.setTenantId(1L);
        notificacionRepository.deleteAll();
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
                .andExpect(jsonPath("$[0].codigo").value("MRP-TEST-W01"))
                .andExpect(jsonPath("$[0].totalArticulosProcesados").value(2));

        mockMvc.perform(get("/api/mrp/corridas/" + corridaId)
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalArticulosProcesados").value(2));

        // HU-22 -> HU-42: la tabla (LT 14 días) se libera en el pasado, y cada mensaje de
        // excepción llega como notificación al planificador. Cada petición limpia el contexto de
        // empresa, así que se restablece antes de consultar los repositorios.
        TenantContext.setTenantId(1L);
        long excepciones = excepcionRepository.count();
        assertTrue(excepciones > 0, "El escenario debe generar al menos una excepción LEAD_TIME_VENCIDO");
        assertEquals(excepciones, notificacionRepository.findAll().stream()
                .filter(n -> n.getTipo() == TipoNotificacion.EXCEPCION_MRP)
                .count());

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

        // Quien ve los reportes del MRP puede elegir la corrida, pero no ejecutarla ni ver sus órdenes
        mockMvc.perform(get("/api/mrp/corridas")
                        .header("Authorization", "Bearer " + tokenSoloReportes))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/mrp/corridas/1/ordenes")
                        .header("Authorization", "Bearer " + tokenSoloReportes))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenSoloReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
