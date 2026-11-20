package bo.edu.uagrm.nexomrp.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Set;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

import org.junit.jupiter.api.AfterEach;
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

import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.PoliticaLote;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.notification.NotificacionRepository;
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
class MrpPoliticaLoteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MrpCorridaRepository corridaRepository;

    @Autowired
    private MrpMatrizPeriodoRepository matrizRepository;

    @Autowired
    private OrdenPlanificadaMrpRepository ordenRepository;

    @Autowired
    private PlanMaestroProduccionRepository mpsRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private BomDetalleRepository bomDetalleRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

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
    private MensajeExcepcionMrpRepository excepcionRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String tokenPlanificador;
    private UnidadMedida unidadPza;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        notificacionRepository.deleteAll();
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        mpsRepository.deleteAll();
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

        Permiso mrpEjecutar = permisoRepository.save(new Permiso("MRP", "EJECUTAR"));
        Permiso mrpConsultar = permisoRepository.save(new Permiso("MRP", "CONSULTAR"));
        Permiso artConsultar = permisoRepository.save(new Permiso("ARTICULOS", "CONSULTAR"));
        Permiso artEditar = permisoRepository.save(new Permiso("ARTICULOS", "EDITAR"));

        Rol rolPlanificador = new Rol("PLANIFICADOR");
        rolPlanificador.setPermisos(Set.of(mrpEjecutar, mrpConsultar, artConsultar, artEditar));
        rolPlanificador = rolRepository.save(rolPlanificador);

        Usuario planificador = new Usuario("Maria", "Planificadora", "maria@nexomrp.com", passwordEncoder.encode("Pass123!"));
        planificador.setRoles(Set.of(rolPlanificador));
        usuarioRepository.save(planificador);

        tokenPlanificador = obtenerToken("maria@nexomrp.com", "Pass123!");
        TenantContext.setTenantId(1L);
        unidadPza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
    }

    /** Las excepciones MRP notifican al planificador; sin esto otras suites no podrían borrar usuarios. */
    @AfterEach
    void limpiarNotificaciones() {
        TenantContext.setTenantId(1L);
        notificacionRepository.deleteAll();
        // Sin dejar artículos ni saldos: otras clases del mismo contexto borran sus artículos y no los esperan.
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        mpsRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        stockRepository.deleteAll();
        almacenRepository.deleteAll();
        articuloRepository.deleteAll();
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
    void testCasoA_CantidadFijaMinimoYMultiplo() throws Exception {
        // Caso A de docs/sprint-2/guia-integracion-mrp-reportes.md: NN = 15, L_min = 50, L_mult = 25 => Q = 50
        Articulo artA = new Articulo(unidadPza, "ART-CASO-A", "Artículo Prueba Caso A",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO);
        artA.setLowLevelCode(0);
        artA = articuloRepository.save(artA);

        ParametroPlanificacion planA = new ParametroPlanificacion(artA);
        planA.setStockSeguridad(BigDecimal.ZERO);
        planA.setPoliticaLote(PoliticaLote.CANTIDAD_FIJA);
        planA.setLoteMinimo(BigDecimal.valueOf(50));
        planA.setLoteMultiplo(BigDecimal.valueOf(25));
        parametroPlanificacionRepository.save(planA);

        // Demanda semana 1 = 15, semana 2 = 20
        LocalDate hoy = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSem1 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(1);
        LocalDate lunesSem2 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(2);

        mpsRepository.save(new PlanMaestroProduccion(1L, artA, lunesSem1.get(wf.weekOfWeekBasedYear()), lunesSem1.get(wf.weekBasedYear()), BigDecimal.valueOf(15)));
        mpsRepository.save(new PlanMaestroProduccion(1L, artA, lunesSem2.get(wf.weekOfWeekBasedYear()), lunesSem2.get(wf.weekBasedYear()), BigDecimal.valueOf(20)));

        MvcResult res = mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"MRP-CASO-A\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Number corridaId = JsonPath.read(res.getResponse().getContentAsString(), "$.id");

        // En semana 1: NN = 15, ROP = 50, IP_1 = 35
        MvcResult resMatriz = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/matriz?articuloId=" + artA.getId())
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Double> ropList = JsonPath.read(resMatriz.getResponse().getContentAsString(), "$[*].recepcionOrdenesPlanificadas");
        List<Double> ipList = JsonPath.read(resMatriz.getResponse().getContentAsString(), "$[*].inventarioProyectado");

        // Semana 1 debe tener ROP = 50.0
        assertTrue(ropList.stream().anyMatch(v -> Math.abs(v - 50.0) < 0.001), "Caso A: ROP debe ser 50.0");
        // Semana 1 debe tener IP = 35.0 (remanente)
        assertTrue(ipList.stream().anyMatch(v -> Math.abs(v - 35.0) < 0.001), "Caso A: Remanente IP debe ser 35.0");

        // Semana 2: con demanda de 20, el remanente de 35 cubre la demanda -> IP_2 = 15, ROP_2 = 0
        assertTrue(ipList.stream().anyMatch(v -> Math.abs(v - 15.0) < 0.001), "Caso A: Semana 2 IP remanente debe ser 15.0");
    }

    @Test
    void testCasoB_CantidadFijaRedondeoMultiploSuperior() throws Exception {
        // Caso B de docs/sprint-2/guia-integracion-mrp-reportes.md: NN = 60, L_min = 50, L_mult = 25 => Q = 75
        Articulo artB = new Articulo(unidadPza, "ART-CASO-B", "Artículo Prueba Caso B",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO);
        artB.setLowLevelCode(0);
        artB = articuloRepository.save(artB);

        ParametroPlanificacion planB = new ParametroPlanificacion(artB);
        planB.setStockSeguridad(BigDecimal.ZERO);
        planB.setPoliticaLote(PoliticaLote.CANTIDAD_FIJA);
        planB.setLoteMinimo(BigDecimal.valueOf(50));
        planB.setLoteMultiplo(BigDecimal.valueOf(25));
        parametroPlanificacionRepository.save(planB);

        LocalDate hoy = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSem1 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(1);

        mpsRepository.save(new PlanMaestroProduccion(1L, artB, lunesSem1.get(wf.weekOfWeekBasedYear()), lunesSem1.get(wf.weekBasedYear()), BigDecimal.valueOf(60)));

        MvcResult res = mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"MRP-CASO-B\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Number corridaId = JsonPath.read(res.getResponse().getContentAsString(), "$.id");

        MvcResult resMatriz = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/matriz?articuloId=" + artB.getId())
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Double> ropList = JsonPath.read(resMatriz.getResponse().getContentAsString(), "$[*].recepcionOrdenesPlanificadas");
        List<Double> ipList = JsonPath.read(resMatriz.getResponse().getContentAsString(), "$[*].inventarioProyectado");

        // ROP debe ser 75.0 (3 x 25)
        assertTrue(ropList.stream().anyMatch(v -> Math.abs(v - 75.0) < 0.001), "Caso B: ROP debe redondearse a 75.0");
        // IP debe ser 15.0 (75 - 60)
        assertTrue(ipList.stream().anyMatch(v -> Math.abs(v - 15.0) < 0.001), "Caso B: IP remanente debe ser 15.0");
    }

    @Test
    void testCasoC_PoliticaPOQConsolidacionPeriodos() throws Exception {
        // Política POQ con periodos_poq = 3
        Articulo artPoq = new Articulo(unidadPza, "ART-POQ", "Artículo Prueba POQ",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 0, BigDecimal.ZERO);
        artPoq.setLowLevelCode(0);
        artPoq = articuloRepository.save(artPoq);

        ParametroPlanificacion planPoq = new ParametroPlanificacion(artPoq);
        planPoq.setStockSeguridad(BigDecimal.ZERO);
        planPoq.setPoliticaLote(PoliticaLote.POQ);
        planPoq.setPeriodosPoq(3);
        parametroPlanificacionRepository.save(planPoq);

        LocalDate hoy = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSem1 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(1);
        LocalDate lunesSem2 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(2);
        LocalDate lunesSem3 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(3);

        // Sem 1: 10, Sem 2: 20, Sem 3: 15 => Consolidación 3 semanas: Q = 10 + 20 + 15 = 45
        mpsRepository.save(new PlanMaestroProduccion(1L, artPoq, lunesSem1.get(wf.weekOfWeekBasedYear()), lunesSem1.get(wf.weekBasedYear()), BigDecimal.valueOf(10)));
        mpsRepository.save(new PlanMaestroProduccion(1L, artPoq, lunesSem2.get(wf.weekOfWeekBasedYear()), lunesSem2.get(wf.weekBasedYear()), BigDecimal.valueOf(20)));
        mpsRepository.save(new PlanMaestroProduccion(1L, artPoq, lunesSem3.get(wf.weekOfWeekBasedYear()), lunesSem3.get(wf.weekBasedYear()), BigDecimal.valueOf(15)));

        MvcResult res = mockMvc.perform(post("/api/mrp/ejecutar")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"MRP-POQ\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Number corridaId = JsonPath.read(res.getResponse().getContentAsString(), "$.id");

        MvcResult resMatriz = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/matriz?articuloId=" + artPoq.getId())
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Double> ropList = JsonPath.read(resMatriz.getResponse().getContentAsString(), "$[*].recepcionOrdenesPlanificadas");

        // La semana 1 debe recibir 45.0
        assertTrue(ropList.stream().anyMatch(v -> Math.abs(v - 45.0) < 0.001), "POQ: Semana 1 debe recibir 45.0 consolidado");

        // Consultar órdenes planificadas: solo debe existir 1 orden para cubrir las 3 semanas
        MvcResult resOrdenes = mockMvc.perform(get("/api/mrp/corridas/" + corridaId + "/ordenes")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andReturn();

        List<Double> cantOrdenes = JsonPath.read(resOrdenes.getResponse().getContentAsString(), "$[*].cantidad");
        assertEquals(1, cantOrdenes.size(), "POQ: Debe emitir exactamente 1 orden consolidada");
        assertEquals(45.0, cantOrdenes.get(0), 0.001);
    }

    @Test
    void testConfiguracionParametrosPlanificacionConPeriodosPoq() throws Exception {
        Articulo art = new Articulo(unidadPza, "ART-PARAM", "Artículo para params",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 5, BigDecimal.TEN);
        art = articuloRepository.save(art);

        String jsonUpdate = """
                {
                    "stockSeguridad": 15.0,
                    "puntoReorden": 25.0,
                    "loteMinimo": 100.0,
                    "loteMultiplo": 50.0,
                    "politicaLote": "POQ",
                    "periodosPoq": 4
                }
                """;

        mockMvc.perform(put("/api/articulos/" + art.getId() + "/parametros-planificacion")
                        .header("Authorization", "Bearer " + tokenPlanificador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.politicaLote").value("POQ"))
                .andExpect(jsonPath("$.periodosPoq").value(4))
                .andExpect(jsonPath("$.loteMinimo").value(100.0))
                .andExpect(jsonPath("$.loteMultiplo").value(50.0));

        // GET para confirmar persistencia
        mockMvc.perform(get("/api/articulos/" + art.getId() + "/parametros-planificacion")
                        .header("Authorization", "Bearer " + tokenPlanificador))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.politicaLote").value("POQ"))
                .andExpect(jsonPath("$.periodosPoq").value(4));
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
