package bo.edu.uagrm.nexomrp.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

import bo.edu.uagrm.nexomrp.bom.Bom;
import bo.edu.uagrm.nexomrp.bom.BomDetalle;
import bo.edu.uagrm.nexomrp.bom.BomDetalleRepository;
import bo.edu.uagrm.nexomrp.bom.BomRepository;
import bo.edu.uagrm.nexomrp.bom.EstadoBom;
import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.catalog.ArticuloRepository;
import bo.edu.uagrm.nexomrp.catalog.ClasificacionAbc;
import bo.edu.uagrm.nexomrp.catalog.OrigenArticulo;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacion;
import bo.edu.uagrm.nexomrp.catalog.ParametroPlanificacionRepository;
import bo.edu.uagrm.nexomrp.catalog.PoliticaLote;
import bo.edu.uagrm.nexomrp.catalog.TipoArticulo;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.mrp.MensajeExcepcionMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpService;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccion;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository;
import bo.edu.uagrm.nexomrp.saas.model.Empresa;
import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;
import bo.edu.uagrm.nexomrp.saas.repository.EmpresaRepository;
import bo.edu.uagrm.nexomrp.saas.repository.PlanSuscripcionRepository;
import bo.edu.uagrm.nexomrp.saas.repository.SuscripcionEmpresaRepository;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest(properties = "app.password-recovery.mail-enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MrpService mrpService;

    @Autowired
    private MrpCorridaRepository corridaRepository;

    @Autowired
    private MrpMatrizPeriodoRepository matrizRepository;

    @Autowired
    private OrdenPlanificadaMrpRepository ordenRepository;

    @Autowired
    private MensajeExcepcionMrpRepository excepcionRepository;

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
    private PermisoRepository permisoRepository;

    @Autowired
    private bo.edu.uagrm.nexomrp.demand.PedidoClienteRepository pedidoClienteRepository;

    @Autowired
    private QbeConsultaGuardadaRepository consultaGuardadaRepository;

    @Autowired
    private PlanSuscripcionRepository planSuscripcionRepository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private SuscripcionEmpresaRepository suscripcionEmpresaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String tokenReportes;
    private String tokenSinPermisos;
    private Long corridaIdGenerada;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        consultaGuardadaRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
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

        // 1. Permisos
        Permiso repConsultar = permisoRepository.save(new Permiso("REPORTES", "CONSULTAR"));
        Permiso repExportar = permisoRepository.save(new Permiso("REPORTES", "EXPORTAR"));
        Permiso mrpEjecutar = permisoRepository.save(new Permiso("MRP", "EJECUTAR"));
        Permiso mrpConsultar = permisoRepository.save(new Permiso("MRP", "CONSULTAR"));

        Rol rolAnalista = new Rol("ANALISTA_REPORTES");
        rolAnalista.setPermisos(Set.of(repConsultar, repExportar, mrpEjecutar, mrpConsultar));
        rolAnalista = rolRepository.save(rolAnalista);

        Rol rolOperador = new Rol("OPERADOR_SIN_REPORTES");
        rolOperador = rolRepository.save(rolOperador);

        Usuario userAnalista = new Usuario("Lucia", "Perez", "lucia@nexomrp.com", passwordEncoder.encode("Pass123!"));
        userAnalista.setRoles(Set.of(rolAnalista));
        usuarioRepository.save(userAnalista);

        Usuario userOperador = new Usuario("Juan", "SinPermiso", "juan@nexomrp.com", passwordEncoder.encode("Pass123!"));
        userOperador.setRoles(Set.of(rolOperador));
        usuarioRepository.save(userOperador);

        tokenReportes = obtenerToken("lucia@nexomrp.com", "Pass123!");
        tokenSinPermisos = obtenerToken("juan@nexomrp.com", "Pass123!");
        TenantContext.setTenantId(1L);

        // 2. Datos Maestros para generar corrida
        UnidadMedida uPza = unidadMedidaRepository.save(new UnidadMedida("Pieza", "PZA"));
        Almacen almacen = new Almacen("Almacen Principal");
        almacen.setActivo(true);
        almacen = almacenRepository.save(almacen);

        // PT: Silla
        Articulo ptSilla = new Articulo(uPza, "PT-SILLA", "Silla Ergonómica", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 5, BigDecimal.valueOf(150));
        ptSilla.setLowLevelCode(0);
        ptSilla.setClasificacionAbc(ClasificacionAbc.A);
        ptSilla = articuloRepository.save(ptSilla);

        // MP: Madera
        Articulo mpMadera = new Articulo(uPza, "MP-MADERA", "Madera Pino 2x2", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 10, BigDecimal.valueOf(30));
        mpMadera.setLowLevelCode(1);
        mpMadera.setClasificacionAbc(ClasificacionAbc.B);
        mpMadera = articuloRepository.save(mpMadera);

        // Planificación
        ParametroPlanificacion pPt = new ParametroPlanificacion(ptSilla);
        pPt.setStockSeguridad(BigDecimal.valueOf(10));
        pPt.setPoliticaLote(PoliticaLote.LOTE_A_LOTE);
        parametroPlanificacionRepository.save(pPt);

        ParametroPlanificacion pMp = new ParametroPlanificacion(mpMadera);
        pMp.setStockSeguridad(BigDecimal.valueOf(20));
        pMp.setPoliticaLote(PoliticaLote.CANTIDAD_FIJA);
        pMp.setLoteMinimo(BigDecimal.valueOf(50));
        pMp.setLoteMultiplo(BigDecimal.valueOf(25));
        parametroPlanificacionRepository.save(pMp);

        // BOM: 1 Silla = 2 Maderas
        Bom bom = new Bom(ptSilla);
        bom.setEstado(EstadoBom.ACTIVO);
        bom = bomRepository.save(bom);
        bomDetalleRepository.save(new BomDetalle(bom, mpMadera, BigDecimal.valueOf(2), BigDecimal.ZERO));

        // Stock físico
        Stock s1 = new Stock(ptSilla, almacen);
        s1.setCantidadDisponible(BigDecimal.valueOf(15));
        stockRepository.save(s1);

        Stock s2 = new Stock(mpMadera, almacen);
        s2.setCantidadDisponible(BigDecimal.valueOf(10));
        stockRepository.save(s2);

        // Demanda MPS: semana 1 = 40 sillas
        LocalDate hoy = LocalDate.now();
        WeekFields wf = WeekFields.ISO;
        LocalDate lunesSem1 = hoy.with(wf.dayOfWeek(), 1).plusWeeks(1);
        mpsRepository.save(new PlanMaestroProduccion(1L, ptSilla, lunesSem1.get(wf.weekOfWeekBasedYear()),
                lunesSem1.get(wf.weekBasedYear()), BigDecimal.valueOf(40)));

        // Ejecutar corrida MRP para tener matriz generada
        var corridaResp = mrpService.ejecutarMrp(null);
        corridaIdGenerada = corridaResp.id();
    }

    private String obtenerToken(String email, String password) throws Exception {
        String json = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");
    }

    @Test
    void testConsultaInventarioProyectadoSemanal() throws Exception {
        // 1. Consulta con corridaId explícito
        MvcResult res = mockMvc.perform(get("/api/reportes/inventario-proyectado?corridaId=" + corridaIdGenerada)
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corridaId").value(corridaIdGenerada))
                .andExpect(jsonPath("$.totalArticulos").value(2))
                .andExpect(jsonPath("$.items[0].periodos.length()").value(12))
                .andReturn();

        List<String> alertas = JsonPath.read(res.getResponse().getContentAsString(), "$.items[0].periodos[*].alerta");
        assertNotNull(alertas);
        assertTrue(alertas.contains("NORMAL") || alertas.contains("SEGURIDAD") || alertas.contains("QUIEBRE"));

        // 2. Consulta sin corridaId (debe resolver automáticamente la última corrida completada)
        mockMvc.perform(get("/api/reportes/inventario-proyectado")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corridaId").value(corridaIdGenerada));
    }

    @Test
    void testPaginacionYFiltroInventarioProyectado() throws Exception {
        // Paginación: page=0, size=1 -> debe retornar 1 artículo
        mockMvc.perform(get("/api/reportes/inventario-proyectado?corridaId=" + corridaIdGenerada + "&page=0&size=1")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalArticulos").value(2))
                .andExpect(jsonPath("$.paginaActual").value(0))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.items.length()").value(1));

        // Filtro por clasificación ABC = A
        mockMvc.perform(get("/api/reportes/inventario-proyectado?corridaId=" + corridaIdGenerada + "&clasificacionAbc=A")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalArticulos").value(1))
                .andExpect(jsonPath("$.items[0].codigo").value("PT-SILLA"));
    }

    @Test
    void testCatalogoEvolucionInventarioYCumplimientoMps() throws Exception {
        // Consultas nativas sobre la matriz MRP y el MPS: deben usar las columnas reales del esquema.
        mockMvc.perform(get("/api/reportes/catalogo/analitica/inventario?corridaId=" + corridaIdGenerada)
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.corridaId").value(corridaIdGenerada))
                .andExpect(jsonPath("$.periodos[0].fechaInicio").value(org.hamcrest.Matchers.matchesPattern("[0-9]{4}-[0-9]{2}-[0-9]{2}")));
        mockMvc.perform(get("/api/reportes/catalogo/mps-cumplimiento")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistros").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void testConsultaFaltantesCriticos() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/reportes/faltantes-criticos?corridaId=" + corridaIdGenerada)
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andReturn();

        List<Object> faltantes = JsonPath.read(res.getResponse().getContentAsString(), "$");
        assertNotNull(faltantes);
        assertTrue(faltantes.size() >= 1, "Debe existir al menos un artículo en faltante crítico o consumo de seguridad");

        String primerCodigo = JsonPath.read(res.getResponse().getContentAsString(), "$[0].codigo");
        assertNotNull(primerCodigo);
        // La acción depende del origen: el PT fabricado se produce y la madera comprada se compra.
        String json = res.getResponse().getContentAsString();
        List<String> accionesPt = JsonPath.read(json, "$[?(@.codigo == 'PT-SILLA')].tipoAccionRecomendada");
        List<String> accionesMp = JsonPath.read(json, "$[?(@.codigo == 'MP-MADERA')].tipoAccionRecomendada");
        assertTrue(accionesPt.stream().allMatch("PRODUCCION"::equals), "PT-SILLA: " + accionesPt);
        assertTrue(accionesMp.stream().allMatch("COMPRA"::equals), "MP-MADERA: " + accionesMp);
        assertTrue(!accionesPt.isEmpty() || !accionesMp.isEmpty());
        // Las órdenes planificadas dejan el proyectado en el stock de seguridad: el faltante es la
        // necesidad neta, nunca cero.
        List<Number> cantidades = JsonPath.read(json, "$[*].cantidadFaltante");
        assertTrue(cantidades.stream().allMatch(c -> c.doubleValue() > 0), "Faltantes sin cantidad: " + cantidades);
    }

    @Test
    void testExportacionExcelInventarioProyectado() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/reportes/inventario-proyectado/export?corridaId=" + corridaIdGenerada + "&formato=xlsx")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().exists("Content-Disposition"))
                .andReturn();

        byte[] bytes = res.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 1000, "El archivo Excel generado debe ser un binario válido mayor a 1KB");
    }

    @Test
    void testExportacionPdfFaltantesCriticos() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/reportes/faltantes-criticos/export?corridaId=" + corridaIdGenerada + "&formato=pdf")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().exists("Content-Disposition"))
                .andReturn();

        byte[] bytes = res.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 500, "El archivo PDF generado debe ser un binario válido mayor a 500 bytes");
        // Validar cabecera mágica de PDF: %PDF-
        assertEquals('%', (char) bytes[0]);
        assertEquals('P', (char) bytes[1]);
        assertEquals('D', (char) bytes[2]);
        assertEquals('F', (char) bytes[3]);
        assertEquals('-', (char) bytes[4]);
    }

    @Test
    void testSeguridadYControlDeAccesoReportes() throws Exception {
        // Petición anónima -> 401
        mockMvc.perform(get("/api/reportes/inventario-proyectado"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/reportes/faltantes-criticos/export?formato=pdf"))
                .andExpect(status().isUnauthorized());

        // Petición sin permiso PERMISO_REPORTES_CONSULTAR -> 403
        mockMvc.perform(get("/api/reportes/inventario-proyectado")
                        .header("Authorization", "Bearer " + tokenSinPermisos))
                .andExpect(status().isForbidden());

        // Petición sin permiso PERMISO_REPORTES_EXPORTAR -> 403
        mockMvc.perform(get("/api/reportes/inventario-proyectado/export?formato=xlsx")
                        .header("Authorization", "Bearer " + tokenSinPermisos))
                .andExpect(status().isForbidden());
    }

    @Test
    void testQbeMetadatosYConsultaDinamica() throws Exception {
        // 1. Obtener metadatos QBE
        mockMvc.perform(get("/api/reportes/qbe/metadatos")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].entidad").value("ARTICULOS"));

        // 2. Ejecutar consulta dinámica QBE de artículos
        String qbeBody = """
                {
                    "entidad": "ARTICULOS",
                    "filtros": [
                        { "campo": "clasificacionAbc", "operador": "IGUAL", "valor": "A" }
                    ],
                    "columnas": ["codigo", "descripcion", "clasificacionAbc"],
                    "ordenCampo": "codigo",
                    "ordenDireccion": "ASC",
                    "pagina": 0,
                    "tamano": 10
                }
                """;

        mockMvc.perform(post("/api/reportes/qbe/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qbeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entidad").value("ARTICULOS"))
                .andExpect(jsonPath("$.filas").isArray());

        // 3. Exportar consulta QBE a CSV
        mockMvc.perform(post("/api/reportes/qbe/exportar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(qbeBody))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")));
    }

    @Test
    void testBiDashboardMetricas() throws Exception {
        mockMvc.perform(get("/api/reportes/bi/dashboard")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis").isArray())
                .andExpect(jsonPath("$.inventarioPorClaseAbc").isArray())
                .andExpect(jsonPath("$.stockPorAlmacen").isArray());
    }

    @Test
    void testAsistenteIaConsultas() throws Exception {
        String consultaBody = """
                {
                    "pregunta": "¿Cuáles son los productos con quiebre de stock urgente?"
                }
                """;

        mockMvc.perform(post("/api/reportes/asistente-ia/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consultaBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intencion").exists())
                .andExpect(jsonPath("$.mensajeTexto").isNotEmpty())
                .andExpect(jsonPath("$.mensajeVoz").isNotEmpty());
    }

    @Test
    void testAsistenteIa_planIntermedio_debeBloquearCon403ModuloNoContratado() throws Exception {
        // 1. Obtener plan INTERMEDIO (que tiene REPORTES pero NO REPORTES_IA) y registrar empresa
        PlanSuscripcion planIntermedio = planSuscripcionRepository.findByNombreIgnoreCase("INTERMEDIO")
                .orElseThrow();
        Empresa empresaIntermedio = empresaRepository.save(new Empresa(
                "EMP-INT-TEST", "Empresa Test Intermedio", "emp-int-test", "MANUFACTURA",
                "NIT-INT-TEST-99"));

        suscripcionEmpresaRepository.save(new SuscripcionEmpresa(
                empresaIntermedio, planIntermedio, LocalDate.now(), LocalDate.now().plusMonths(1),
                "ACTIVA", "SISTEMA", BigDecimal.ZERO));

        // 2. Crear usuario con permiso de consulta de reportes en la empresa con plan INTERMEDIO
        TenantContext.setTenantId(empresaIntermedio.getId());
        Rol rolAnalista = rolRepository.findByNombre("ANALISTA_REPORTES").orElseThrow();
        Usuario userIntermedio = new Usuario("Carlos", "Intermedio", "carlos.intermedio@test.com",
                passwordEncoder.encode("Pass123!"));
        userIntermedio.setRoles(Set.of(rolAnalista));
        usuarioRepository.save(userIntermedio);

        String tokenIntermedio = obtenerToken("carlos.intermedio@test.com", "Pass123!");

        // 3. /api/reportes/asistente-ia/consultar debe ser bloqueado con 403 Forbidden indicando REPORTES_IA
        String consultaBody = "{\"pregunta\":\"¿Cuáles son los productos con quiebre de stock urgente?\"}";
        mockMvc.perform(post("/api/reportes/asistente-ia/consultar")
                        .header("Authorization", "Bearer " + tokenIntermedio)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consultaBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("MODULO_NO_CONTRATADO"))
                .andExpect(jsonPath("$.moduloRequerido").value("REPORTES_IA"));

        // 4. Los demás endpoints de reportes (ej. catálogo) deben continuar funcionando con 200 OK (requieren REPORTES)
        mockMvc.perform(get("/api/reportes/catalogo")
                        .header("Authorization", "Bearer " + tokenIntermedio))
                .andExpect(status().isOk());
    }

    @Test
    void testAsistenteIa_sinPermisoRbac_debeRetornar403() throws Exception {
        // Usuario sin PERMISO_REPORTES_CONSULTAR debe recibir 403 Forbidden por Spring Security
        String consultaBody = "{\"pregunta\":\"¿Faltantes urgentes?\"}";
        mockMvc.perform(post("/api/reportes/asistente-ia/consultar")
                        .header("Authorization", "Bearer " + tokenSinPermisos)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consultaBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void testQbeInterpretacionLenguajeNatural() throws Exception {
        String promptBody = """
                {
                    "prompt": "Mostrar todos los artículos fabricados de clase A con lead time mayor a 3 días"
                }
                """;

        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(promptBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entidadDetectada").value("ARTICULOS"))
                .andExpect(jsonPath("$.consulta.entidad").value("ARTICULOS"))
                .andExpect(jsonPath("$.consulta.filtros").isArray())
                .andExpect(jsonPath("$.explicacion").isNotEmpty())
                .andExpect(jsonPath("$.sugerencias").isArray());
    }

    @Test
    void testObtenerCatalogoReportesPredefinidos() throws Exception {
        mockMvc.perform(get("/api/reportes/catalogo")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].codigo").value("INVENTARIO_PROYECTADO"))
                .andExpect(jsonPath("$[1].codigo").value("FALTANTES_CRITICOS"))
                .andExpect(jsonPath("$[2].codigo").value("KARDEX_VALORIZADO"))
                .andExpect(jsonPath("$[3].codigo").value("CATALOGO_ABC"))
                .andExpect(jsonPath("$[4].codigo").value("MPS_CUMPLIMIENTO"))
                .andExpect(jsonPath("$[5].codigo").value("PEDIDOS_CLIENTES"));
    }

    @Test
    void testObtenerReporteArticulosAbcPaginado() throws Exception {
        mockMvc.perform(get("/api/reportes/catalogo/articulos-abc")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoReporte").value("CATALOGO_ABC"))
                .andExpect(jsonPath("$.datos").isArray())
                .andExpect(jsonPath("$.totalRegistros").value(2));
    }

    @Test
    void testExportacionReporteGeneralCatalogoPdf() throws Exception {
        MvcResult res = mockMvc
                .perform(get("/api/reportes/catalogo/exportar?codigoReporte=CATALOGO_ABC&formato=pdf")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn();

        byte[] bytes = res.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 500);
        assertEquals('%', (char) bytes[0]);
        assertEquals('P', (char) bytes[1]);
        assertEquals('D', (char) bytes[2]);
        assertEquals('F', (char) bytes[3]);
    }

    @Test
    void testGuardarYListarConsultaQbe() throws Exception {
        String requestBody = """
                {
                    "nombre": "Artículos Terminados A",
                    "descripcion": "Consulta frecuente de productos clave",
                    "entidad": "ARTICULOS",
                    "configuracionJson": "{\\"entidad\\":\\"ARTICULOS\\",\\"filtros\\":[]}"
                }
                """;

        // 1. Guardar consulta
        mockMvc.perform(post("/api/reportes/qbe/consultas-guardadas")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Artículos Terminados A"))
                .andExpect(jsonPath("$.entidad").value("ARTICULOS"));

        // 2. Listar consultas guardadas
        mockMvc.perform(get("/api/reportes/qbe/consultas-guardadas")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Artículos Terminados A"));
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        TenantContext.setTenantId(1L);
        consultaGuardadaRepository.deleteAll();
        pedidoClienteRepository.deleteAll();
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

        // Limpiar empresa y suscripción de prueba si fueron creadas
        empresaRepository.findByCodigoEmpresa("EMP-INT-TEST").ifPresent(emp -> {
            suscripcionEmpresaRepository.deleteAll(
                    suscripcionEmpresaRepository.findByEmpresaIdOrderByFechaFinDesc(emp.getId()));
            empresaRepository.delete(emp);
        });
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
