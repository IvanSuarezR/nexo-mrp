package bo.edu.uagrm.nexomrp.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;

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
import bo.edu.uagrm.nexomrp.catalog.ClasificacionAbc;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.demand.EstadoPedido;
import bo.edu.uagrm.nexomrp.demand.PedidoCliente;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteDetalle;
import bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventario;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository;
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

/** HU-34 a HU-36 con el cálculo del servidor (sin servicio de Python, como en una instalación sin ANALITICA_URL). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class IaIntegrationTest {

    private static final String PLANIFICADORA = "ana.ia@nexo.test";
    private static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    @Autowired MockMvc mockMvc;
    @Autowired ArticuloRepository articuloRepository;
    @Autowired UnidadMedidaRepository unidadRepository;
    @Autowired ParametroPlanificacionRepository parametroRepository;
    @Autowired PedidoClienteRepository pedidoRepository;
    @Autowired PlanMaestroProduccionRepository mpsRepository;
    @Autowired AlmacenRepository almacenRepository;
    @Autowired MovimientoInventarioRepository movimientoRepository;
    @Autowired SugerenciaParametroRepository sugerenciaRepository;
    @Autowired AnomaliaDetectadaRepository anomaliaRepository;
    @Autowired NotificacionRepository notificacionRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired RolRepository rolRepository;
    @Autowired PermisoRepository permisoRepository;

    private Articulo mesa;
    private Articulo pino;

    @BeforeEach
    void setUp() {
        TenantContext.setTenantId(1L);
        limpiar();
        Permiso ver = permisoRepository.findByModuloAndAccion("NOTIFICACIONES", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("NOTIFICACIONES", "CONSULTAR")));
        Permiso reportes = permisoRepository.findByModuloAndAccion("REPORTES", "CONSULTAR")
                .orElseGet(() -> permisoRepository.save(new Permiso("REPORTES", "CONSULTAR")));
        Rol rol = new Rol("ANALISTA_IA_PRUEBA");
        rol.setPermisos(java.util.Set.of(ver, reportes));
        rol = rolRepository.save(rol);
        Usuario ana = new Usuario("Ana", "Planificadora", PLANIFICADORA, "hash");
        ana.setRoles(java.util.Set.of(rol));
        ana = usuarioRepository.save(ana);

        UnidadMedida u = unidadRepository.save(new UnidadMedida("Pieza IA", "pzi"));
        mesa = articuloRepository.save(new Articulo(u, "PT-MESA-IA", "Mesa", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 7, BigDecimal.ONE));
        pino = new Articulo(u, "MP-PINO-IA", "Pino", TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 14,
                BigDecimal.ONE);
        pino.setClasificacionAbc(ClasificacionAbc.A);
        pino = articuloRepository.save(pino);
        Almacen almacen = almacenRepository.save(new Almacen("Almacén IA"));

        LocalDate lunes = LocalDate.now(ZONA).with(java.time.DayOfWeek.MONDAY);
        // Demanda creciente de mesas en las últimas 8 semanas: 10, 12, …, 24.
        for (int i = 8; i >= 1; i--) {
            PedidoCliente p = new PedidoCliente("PED-IA-" + i, "Cliente " + i, lunes.minusWeeks(i).plusDays(2));
            p.setEstado(EstadoPedido.COMPLETADO);
            p.addDetalle(new PedidoClienteDetalle(mesa, BigDecimal.valueOf(10 + 2L * (8 - i))));
            pedidoRepository.save(p);
        }
        // Consumo de pino de 10 por semana, con un pico de 60 la semana pasada.
        for (int i = 12; i >= 1; i--) {
            MovimientoInventario m = new MovimientoInventario(pino, almacen, ana, null, TipoMovimiento.SALIDA,
                    BigDecimal.valueOf(i == 1 ? 60 : (i % 2 == 0 ? 10 : 11)), "Consumo de prueba");
            m.setFecha(lunes.minusWeeks(i).plusDays(1).atStartOfDay(ZONA).toInstant());
            movimientoRepository.save(m);
        }
    }

    @AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        limpiar();
        TenantContext.clear();
    }

    private void limpiar() {
        notificacionRepository.deleteAll();
        anomaliaRepository.deleteAll();
        sugerenciaRepository.deleteAll();
        mpsRepository.deleteAll();
        pedidoRepository.deleteAll();
        movimientoRepository.deleteAll();
        parametroRepository.deleteAll();
        articuloRepository.deleteAll();
        almacenRepository.deleteAll();
        usuarioRepository.findByEmailIgnoreCase(PLANIFICADORA).ifPresent(usuarioRepository::delete);
        rolRepository.findByNombreIgnoreCase("ANALISTA_IA_PRUEBA").ifPresent(rolRepository::delete);
    }

    private static RequestPostProcessor con(String... permisos) {
        return user(PLANIFICADORA).authorities(Arrays.stream(permisos).map(p -> new SimpleGrantedAuthority("PERMISO_" + p)).toList());
    }

    @Test
    void elPronosticoSigueLaTendenciaYSeLlevaAlPlanMaestroComoPropuesta() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/ia/pronostico").param("semanas", "4").with(con("MPS_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motor").value(ServicioIaCliente.MOTOR_LOCAL))
                .andExpect(jsonPath("$.articulos.length()").value(1))
                .andExpect(jsonPath("$.articulos[0].codigo").value("PT-MESA-IA"))
                .andExpect(jsonPath("$.articulos[0].pronostico.length()").value(4))
                .andReturn();
        double primera = JsonPath.<Double>read(r.getResponse().getContentAsString(), "$.articulos[0].pronostico[0].cantidad");
        assertThat(primera).isGreaterThan(20);
        int anio = JsonPath.read(r.getResponse().getContentAsString(), "$.articulos[0].pronostico[0].anio");
        int semana = JsonPath.read(r.getResponse().getContentAsString(), "$.articulos[0].pronostico[0].semana");

        mockMvc.perform(post("/api/ia/pronostico/aplicar").with(con("MPS_CONSULTAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/ia/pronostico/aplicar").with(con("MPS_EDITAR")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"articuloId\": %d, \"semanas\": [{\"anio\": %d, \"semana\": %d, \"cantidad\": %s}]}"
                                .formatted(mesa.getId(), anio, semana, primera)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semanas").value(1));
        TenantContext.setTenantId(1L);
        assertThat(mpsRepository.findAll()).singleElement().satisfies(m -> {
            assertThat(m.getCantidadPronosticada().doubleValue()).isEqualTo(primera);
            assertThat(m.getCantidadMpsFinal().doubleValue()).isEqualTo(primera);
        });
    }

    @Test
    void laSugerenciaDeParametrosSeAceptaOSeDescarta() throws Exception {
        MvcResult r = mockMvc.perform(post("/api/ia/parametros/calcular").with(con("ARTICULOS_EDITAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("MP-PINO-IA"))
                .andExpect(jsonPath("$[0].nivelServicio").value(98))
                .andReturn();
        TenantContext.setTenantId(1L);
        long id = ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$[0].id")).longValue();
        double ss = JsonPath.<Double>read(r.getResponse().getContentAsString(), "$[0].stockSeguridadSugerido");

        mockMvc.perform(post("/api/ia/parametros/" + id + "/aceptar").with(con("ARTICULOS_EDITAR")))
                .andExpect(status().isOk());
        TenantContext.setTenantId(1L);
        assertThat(parametroRepository.findWithArticuloByArticuloId(pino.getId())).get()
                .satisfies(p -> assertThat(p.getStockSeguridad().doubleValue()).isEqualTo(ss));
        mockMvc.perform(post("/api/ia/parametros/" + id + "/descartar").with(con("ARTICULOS_EDITAR")))
                .andExpect(status().isConflict());
    }

    @Test
    void unConsumoFueraDeLoNormalSeDetectaYSeAvisaUnaVez() throws Exception {
        mockMvc.perform(post("/api/ia/anomalias/detectar").with(con("REPORTES_CONSULTAR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nuevas").value(1))
                .andExpect(jsonPath("$.anomalias[0].tipo").value("CONSUMO"))
                .andExpect(jsonPath("$.anomalias[0].descripcion").value(org.hamcrest.Matchers.containsString("fue 60 pzi")));
        mockMvc.perform(post("/api/ia/anomalias/detectar").with(con("REPORTES_CONSULTAR")))
                .andExpect(jsonPath("$.nuevas").value(0));
        TenantContext.setTenantId(1L);
        // Solo los avisos de la planificadora: otra clase del mismo contexto puede dejar cuentas con el mismo permiso.
        Long planificadoraId = usuarioRepository.findByEmailIgnoreCase(PLANIFICADORA).orElseThrow().getId();
        assertThat(notificacionRepository.findAll()).filteredOn(n -> n.getUsuario().getId().equals(planificadoraId))
                .singleElement().satisfies(n -> assertThat(n.getTipo()).isEqualTo(TipoNotificacion.ANOMALIA));
    }
}
