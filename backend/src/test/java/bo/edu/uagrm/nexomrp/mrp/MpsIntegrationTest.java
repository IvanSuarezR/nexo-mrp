package bo.edu.uagrm.nexomrp.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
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
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

/**
 * Pruebas de integración de HU-17 (Plan Maestro de Producción): CRUD, multi-tenant, permisos y
 * consolidación de pedidos firmes como demanda del MPS.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MpsIntegrationTest {

    private static final String MPS = "/api/mps";
    /** Lunes de la semana ISO 44 de 2026. */
    private static final LocalDate LUNES_S44_2026 = LocalDate.of(2026, 10, 26);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlanMaestroProduccionRepository mpsRepository;

    @Autowired
    private ArticuloRepository articuloRepository;

    @Autowired
    private ParametroPlanificacionRepository parametroPlanificacionRepository;

    @Autowired
    private BomDetalleRepository bomDetalleRepository;

    @Autowired
    private BomRepository bomRepository;

    @Autowired
    private UnidadMedidaRepository unidadMedidaRepository;

    @Autowired
    private PedidoClienteRepository pedidoClienteRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private AlmacenRepository almacenRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private PermisoRepository permisoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UnidadMedida unidad;
    private Articulo ptMesa;
    private Articulo mpTabla;
    private Almacen almacen;

    private String tokenJefe;
    private String tokenPlanificador;
    private String tokenPlanificadorTenant2;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        mpsRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
        stockRepository.deleteAll();
        almacenRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
        unidadMedidaRepository.deleteAll();
        usuarioRepository.deleteAll();
        rolRepository.deleteAll();
        permisoRepository.deleteAll();
        almacen = null;

        Permiso mpsConsultar = permisoRepository.save(new Permiso("MPS", "CONSULTAR"));
        Permiso mpsCrear = permisoRepository.save(new Permiso("MPS", "CREAR"));
        Permiso mpsEditar = permisoRepository.save(new Permiso("MPS", "EDITAR"));
        Permiso mpsEliminar = permisoRepository.save(new Permiso("MPS", "ELIMINAR"));

        Rol jefe = new Rol("JEFE_PRODUCCION");
        jefe.setPermisos(Set.of(mpsConsultar, mpsCrear, mpsEditar, mpsEliminar));
        jefe = rolRepository.save(jefe);

        Rol planificador = new Rol("PLANIFICADOR");
        planificador.setPermisos(Set.of(mpsConsultar));
        planificador = rolRepository.save(planificador);

        Usuario usuarioJefe = new Usuario("Ana", "Jefe", "jefe@nexomrp.com", passwordEncoder.encode("Pass123!"));
        usuarioJefe.setEmpresaId(1L);
        usuarioJefe.setRoles(Set.of(jefe));
        usuarioRepository.save(usuarioJefe);

        Usuario usuarioPlanificador = new Usuario("Juan", "Planificador", "plan@nexomrp.com", passwordEncoder.encode("Pass123!"));
        usuarioPlanificador.setEmpresaId(1L);
        usuarioPlanificador.setRoles(Set.of(planificador));
        usuarioRepository.save(usuarioPlanificador);

        Usuario usuarioPlanificadorT2 = new Usuario("Juan2", "Planificador2", "plan2@nexomrp.com", passwordEncoder.encode("Pass123!"));
        usuarioPlanificadorT2.setEmpresaId(2L);
        usuarioPlanificadorT2.setRoles(Set.of(planificador));
        usuarioRepository.save(usuarioPlanificadorT2);

        tokenJefe = obtenerToken("jefe@nexomrp.com", "Pass123!");
        tokenPlanificador = obtenerToken("plan@nexomrp.com", "Pass123!");
        tokenPlanificadorTenant2 = obtenerToken("plan2@nexomrp.com", "Pass123!");
        TenantContext.setTenantId(1L);

        unidad = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        ptMesa = crearArticulo("PT-MESA", TipoArticulo.PRODUCTO_TERMINADO, 0);
        mpTabla = crearArticulo("MP-TABLA", TipoArticulo.MATERIA_PRIMA, 1);
    }

    /**
     * El perfil de pruebas comparte una única base H2 en memoria entre clases; el setUp limpia
     * primero las entidades dependientes para que el orden de ejecución no afecte las pruebas.
     */
    @AfterEach
    void limpiarDatos() {
        TenantContext.setTenantId(1L);
        mpsRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
        stockRepository.deleteAll();
        // Sin dejar artículos ni saldos: otras clases del mismo contexto borran sus artículos y no los esperan.
        almacenRepository.deleteAll();
        parametroPlanificacionRepository.deleteAll();
        bomDetalleRepository.deleteAll();
        bomRepository.deleteAll();
        articuloRepository.deleteAll();
    }

    // ---------------------------------------------------------------- creación

    @Test
    void crear_calculaMpsFinalComoMaximoDePronosticoYPedidosFirmes() throws Exception {
        MvcResult result = mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "100", "40", null)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.codigoArticulo").value("PT-MESA"))
            .andExpect(jsonPath("$.anio").value(2026))
            .andExpect(jsonPath("$.semanaPeriodo").value(44))
            .andReturn();

        assertEquals(0, decimal(result, "$.cantidadMpsFinal").compareTo(new BigDecimal("100")));
        assertEquals(0, decimal(result, "$.cantidadPedidosFirmes").compareTo(new BigDecimal("40")));
    }

    @Test
    void crear_cuandoSeOmiteMpsFinalYNoHayCantidades_dejaCero() throws Exception {
        MvcResult result = mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 45, null, null, null)))
            .andExpect(status().isCreated())
            .andReturn();

        assertEquals(0, decimal(result, "$.cantidadMpsFinal").compareTo(BigDecimal.ZERO));
    }

    @Test
    void crear_duplicado_devuelve409() throws Exception {
        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "10", null, null)))
            .andExpect(status().isCreated());

        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "20", null, null)))
            .andExpect(status().isConflict());
    }

    @Test
    void crear_articuloNoProductoTerminado_devuelve400() throws Exception {
        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(mpTabla.getId(), 2026, 44, "10", null, null)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void crear_articuloInexistente_devuelve404() throws Exception {
        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(999999L, 2026, 44, "10", null, null)))
            .andExpect(status().isNotFound());
    }

    @Test
    void crear_semanaFueraDeRango_devuelve400() throws Exception {
        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 54, "10", null, null)))
            .andExpect(status().isBadRequest());
    }

    // ----------------------------------------------------------------- consulta

    @Test
    void listar_filtraPorArticuloYAnio() throws Exception {
        crearMps(ptMesa, 2026, 44, new BigDecimal("100"));
        crearMps(ptMesa, 2026, 45, new BigDecimal("120"));
        crearMps(mpTabla, 2026, 44, new BigDecimal("5"));

        mockMvc.perform(get(MPS)
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", String.valueOf(ptMesa.getId()))
                .param("anio", "2026"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].semanaPeriodo").value(44))
            .andExpect(jsonPath("$[1].semanaPeriodo").value(45));

        mockMvc.perform(get(MPS).header("Authorization", bearer(tokenPlanificador)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void listar_rangoDeSemanasInvalido_devuelve400() throws Exception {
        mockMvc.perform(get(MPS)
                .header("Authorization", bearer(tokenPlanificador))
                .param("semanaDesde", "10")
                .param("semanaHasta", "5"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void obtener_filaAjenaAlTenant_devuelve404() throws Exception {
        Long id = crearMps(ptMesa, 2026, 44, new BigDecimal("100"));

        mockMvc.perform(get(MPS + "/" + id).header("Authorization", bearer(tokenJefe)))
            .andExpect(status().isOk());

        mockMvc.perform(get(MPS + "/" + id)
                .header("Authorization", bearer(tokenPlanificadorTenant2)))
            .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- edición

    @Test
    void actualizar_cambiaCantidades() throws Exception {
        Long id = crearMps(ptMesa, 2026, 44, new BigDecimal("100"));

        MvcResult result = mockMvc.perform(put(MPS + "/" + id)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "150", "30", null)))
            .andExpect(status().isOk())
            .andReturn();

        assertEquals(0, decimal(result, "$.cantidadMpsFinal").compareTo(new BigDecimal("150")));
        assertEquals(0, decimal(result, "$.cantidadPedidosFirmes").compareTo(new BigDecimal("30")));
    }

    @Test
    void actualizar_aClaveYaExistente_devuelve409() throws Exception {
        Long idOriginal = crearMps(ptMesa, 2026, 44, new BigDecimal("100"));
        Long idOtro = crearMps(ptMesa, 2026, 45, new BigDecimal("120"));

        // Mover el segundo a la misma semana/año que el primero debe fallar.
        mockMvc.perform(put(MPS + "/" + idOtro)
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "120", null, null)))
            .andExpect(status().isConflict());

        // La fila original sigue intacta.
        mockMvc.perform(get(MPS + "/" + idOriginal).header("Authorization", bearer(tokenJefe)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.semanaPeriodo").value(44));
    }

    // -------------------------------------------------------------- eliminación

    @Test
    void eliminar_borraLaFila() throws Exception {
        Long id = crearMps(ptMesa, 2026, 44, new BigDecimal("100"));

        mockMvc.perform(delete(MPS + "/" + id).header("Authorization", bearer(tokenJefe)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get(MPS + "/" + id).header("Authorization", bearer(tokenJefe)))
            .andExpect(status().isNotFound());
    }

    // ----------------------------------------------------------------- permisos

    @Test
    void planificador_soloConsulta_noPuedeEscribir() throws Exception {
        mockMvc.perform(get(MPS).header("Authorization", bearer(tokenPlanificador)))
            .andExpect(status().isOk());

        mockMvc.perform(post(MPS)
                .header("Authorization", bearer(tokenPlanificador))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoMps(ptMesa.getId(), 2026, 44, "10", null, null)))
            .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------ consolidación

    @Test
    void consolidar_creaFilaMpsConLosPedidosFirmes() throws Exception {
        crearPedido(ptMesa, LUNES_S44_2026, new BigDecimal("30"), EstadoPedido.CONFIRMADO);

        MvcResult result = mockMvc.perform(post(MPS + "/consolidar")
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"desde\":\"2026-10-26\",\"hasta\":\"2026-10-26\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.filas").value(1))
            .andExpect(jsonPath("$.mps[0].semanaPeriodo").value(44))
            .andExpect(jsonPath("$.mps[0].anio").value(2026))
            .andReturn();

        assertEquals(0, decimal(result, "$.mps[0].cantidadPedidosFirmes").compareTo(new BigDecimal("30")));
        assertEquals(0, decimal(result, "$.mps[0].cantidadMpsFinal").compareTo(new BigDecimal("30")));
    }

    @Test
    void consolidar_cuandoElPronosticoSuperaLosPedidos_prevaleceElPronostico() throws Exception {
        crearMpsConPronostico(ptMesa, 2026, 44, new BigDecimal("500"));
        crearPedido(ptMesa, LUNES_S44_2026, new BigDecimal("30"), EstadoPedido.CONFIRMADO);

        MvcResult result = mockMvc.perform(post(MPS + "/consolidar")
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"desde\":\"2026-10-26\",\"hasta\":\"2026-10-26\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.filas").value(1))
            .andReturn();

        assertEquals(0, decimal(result, "$.mps[0].cantidadPedidosFirmes").compareTo(new BigDecimal("30")));
        assertEquals(0, decimal(result, "$.mps[0].cantidadMpsFinal").compareTo(new BigDecimal("500")));
    }

    @Test
    void consolidar_ignoraPedidosNoConfirmados() throws Exception {
        crearPedido(ptMesa, LUNES_S44_2026, new BigDecimal("30"), EstadoPedido.BORRADOR);

        mockMvc.perform(post(MPS + "/consolidar")
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"desde\":\"2026-10-26\",\"hasta\":\"2026-10-26\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.filas").value(0));
    }

    // ------------------------------------------------------------ ATP (HU-18)

    @Test
    void atp_conStockYPedidosFirmes_descuentaLaDemandaDeLaBanda() throws Exception {
        crearStock(ptMesa, new BigDecimal("50"));
        crearMps(ptMesa, 2026, 44, new BigDecimal("100"));
        crearPedido(ptMesa, LUNES_S44_2026.plusWeeks(1), new BigDecimal("30"), EstadoPedido.CONFIRMADO);

        MvcResult result = mockMvc.perform(get(MPS + "/atp")
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", String.valueOf(ptMesa.getId()))
                .param("anio", "2026"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.periodos.length()").value(1))
            .andExpect(jsonPath("$.periodos[0].semanaPeriodo").value(44))
            .andExpect(jsonPath("$.periodos[0].anio").value(2026))
            .andReturn();

        assertEquals(0, decimal(result, "$.stockInicial").compareTo(new BigDecimal("50")));
        assertEquals(0, decimal(result, "$.periodos[0].pedidosFirmes").compareTo(new BigDecimal("30")));
        // ATP = 100 de MPS + 50 de stock - 30 de pedidos firmes de la banda
        assertEquals(0, decimal(result, "$.periodos[0].atp").compareTo(new BigDecimal("120")));
    }

    @Test
    void atp_conDosRecepciones_abreUnaBandaPorRecepcion() throws Exception {
        crearMps(ptMesa, 2026, 44, new BigDecimal("100"));
        crearMps(ptMesa, 2026, 46, new BigDecimal("80"));
        crearPedido(ptMesa, LUNES_S44_2026.plusWeeks(1), new BigDecimal("30"), EstadoPedido.CONFIRMADO);
        crearPedido(ptMesa, LUNES_S44_2026.plusWeeks(2), new BigDecimal("20"), EstadoPedido.CONFIRMADO);

        MvcResult result = mockMvc.perform(get(MPS + "/atp")
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", String.valueOf(ptMesa.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.periodos.length()").value(2))
            .andReturn();

        assertEquals(0, decimal(result, "$.periodos[0].atp").compareTo(new BigDecimal("70")));
        assertEquals(0, decimal(result, "$.periodos[1].atp").compareTo(new BigDecimal("60")));
    }

    @Test
    void atp_sinFilasMps_devuelveSoloElStock() throws Exception {
        crearStock(ptMesa, new BigDecimal("15"));

        MvcResult result = mockMvc.perform(get(MPS + "/atp")
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", String.valueOf(ptMesa.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.periodos.length()").value(0))
            .andReturn();

        assertEquals(0, decimal(result, "$.stockInicial").compareTo(new BigDecimal("15")));
    }

    @Test
    void atp_semanaDesdeMayorQueHasta_devuelve400() throws Exception {
        mockMvc.perform(get(MPS + "/atp")
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", String.valueOf(ptMesa.getId()))
                .param("semanaDesde", "10")
                .param("semanaHasta", "5"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void atp_articuloInexistente_devuelve404() throws Exception {
        mockMvc.perform(get(MPS + "/atp")
                .header("Authorization", bearer(tokenPlanificador))
                .param("idArticulo", "999999"))
            .andExpect(status().isNotFound());
    }

    @Test
    void consolidar_persisteElAtpCalculadoEnElMps() throws Exception {
        crearStock(ptMesa, new BigDecimal("50"));
        crearPedido(ptMesa, LUNES_S44_2026, new BigDecimal("30"), EstadoPedido.CONFIRMADO);

        MvcResult consolidacion = mockMvc.perform(post(MPS + "/consolidar")
                .header("Authorization", bearer(tokenJefe))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"desde\":\"2026-10-26\",\"hasta\":\"2026-10-26\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.filas").value(1))
            .andReturn();

        // MPS = 30 (pedidos firmes) + 50 de stock - 30 de la banda = 50.
        assertEquals(0, decimal(consolidacion, "$.mps[0].disponibleParaPrometer")
            .compareTo(new BigDecimal("50")));

        Long id = decimal(consolidacion, "$.mps[0].id").longValue();
        MvcResult detalle = mockMvc.perform(get(MPS + "/" + id)
                .header("Authorization", bearer(tokenJefe)))
            .andExpect(status().isOk())
            .andReturn();
        assertEquals(0, decimal(detalle, "$.disponibleParaPrometer").compareTo(new BigDecimal("50")));
    }

    // ------------------------------------------------------------------ apoyo

    private void crearStock(Articulo articulo, BigDecimal cantidad) {
        if (almacen == null) {
            almacen = almacenRepository.save(new Almacen("Almacén central"));
        }
        Stock stock = new Stock(articulo, almacen);
        stock.setCantidadDisponible(cantidad);
        stockRepository.save(stock);
    }

    private Articulo crearArticulo(String codigo, TipoArticulo tipo, int nivel) {
        Articulo articulo = new Articulo(unidad, codigo, "Artículo " + codigo, tipo,
            OrigenArticulo.FABRICADO, 7, BigDecimal.valueOf(100));
        articulo.setLowLevelCode(nivel);
        return articuloRepository.save(articulo);
    }

    private Long crearMps(Articulo articulo, int anio, int semana, BigDecimal cantidad) {
        PlanMaestroProduccion mps = new PlanMaestroProduccion(1L, articulo, semana, anio, cantidad);
        return mpsRepository.save(mps).getId();
    }

    private Long crearMpsConPronostico(Articulo articulo, int anio, int semana, BigDecimal pronosticada) {
        PlanMaestroProduccion mps = new PlanMaestroProduccion();
        mps.setEmpresaId(1L);
        mps.setArticulo(articulo);
        mps.setAnio(anio);
        mps.setSemanaPeriodo(semana);
        mps.setCantidadPronosticada(pronosticada);
        mps.setCantidadMpsFinal(pronosticada);
        return mpsRepository.save(mps).getId();
    }

    private void crearPedido(Articulo articulo, LocalDate fechaComprometida, BigDecimal cantidad, EstadoPedido estado) {
        PedidoCliente pedido = new PedidoCliente("PED-" + System.nanoTime(), "Cliente Demo", fechaComprometida);
        pedido.setEstado(estado);
        pedido.addDetalle(new PedidoClienteDetalle(articulo, cantidad));
        pedidoClienteRepository.save(pedido);
    }

    private String cuerpoMps(Long idArticulo, int anio, int semana, String pronosticada, String firmes, String mpsFinal) {
        StringBuilder json = new StringBuilder("{")
            .append("\"idArticulo\":").append(idArticulo)
            .append(",\"anio\":").append(anio)
            .append(",\"semanaPeriodo\":").append(semana);
        if (pronosticada != null) {
            json.append(",\"cantidadPronosticada\":").append(pronosticada);
        }
        if (firmes != null) {
            json.append(",\"cantidadPedidosFirmes\":").append(firmes);
        }
        if (mpsFinal != null) {
            json.append(",\"cantidadMpsFinal\":").append(mpsFinal);
        }
        return json.append("}").toString();
    }

    private BigDecimal decimal(MvcResult result, String path) throws Exception {
        Object valor = JsonPath.read(result.getResponse().getContentAsString(), path);
        return new BigDecimal(String.valueOf((Object) valor));
    }

    private String bearer(String token) {
        return "Bearer " + token;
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
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
