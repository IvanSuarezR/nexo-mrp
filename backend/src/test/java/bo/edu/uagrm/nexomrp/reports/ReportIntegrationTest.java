package bo.edu.uagrm.nexomrp.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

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
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedor;
import bo.edu.uagrm.nexomrp.compras.ArticuloProveedorRepository;
import bo.edu.uagrm.nexomrp.compras.Proveedor;
import bo.edu.uagrm.nexomrp.compras.ProveedorRepository;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.inventory.AlmacenRepository;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventario;
import bo.edu.uagrm.nexomrp.inventory.MovimientoInventarioRepository;
import bo.edu.uagrm.nexomrp.inventory.Stock;
import bo.edu.uagrm.nexomrp.inventory.StockRepository;
import bo.edu.uagrm.nexomrp.inventory.TipoMovimiento;
import bo.edu.uagrm.nexomrp.mrp.EstadoCorrida;
import bo.edu.uagrm.nexomrp.mrp.MensajeExcepcionMrp;
import bo.edu.uagrm.nexomrp.mrp.MensajeExcepcionMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.mrp.MrpCorridaRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpMatrizPeriodoRepository;
import bo.edu.uagrm.nexomrp.mrp.MrpService;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrp;
import bo.edu.uagrm.nexomrp.mrp.OrdenPlanificadaMrpRepository;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccion;
import bo.edu.uagrm.nexomrp.mrp.PlanMaestroProduccionRepository;
import bo.edu.uagrm.nexomrp.mrp.TipoCorrida;
import bo.edu.uagrm.nexomrp.mrp.TipoOrdenMrp;
import bo.edu.uagrm.nexomrp.security.Permiso;
import bo.edu.uagrm.nexomrp.security.PermisoRepository;
import bo.edu.uagrm.nexomrp.security.Rol;
import bo.edu.uagrm.nexomrp.security.RolRepository;
import bo.edu.uagrm.nexomrp.security.Usuario;
import bo.edu.uagrm.nexomrp.security.UsuarioRepository;
import bo.edu.uagrm.nexomrp.settings.SettingsDtos;
import bo.edu.uagrm.nexomrp.settings.SettingsService;
import bo.edu.uagrm.nexomrp.settings.UnidadMedida;
import bo.edu.uagrm.nexomrp.settings.UnidadMedidaRepository;

@SpringBootTest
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
    private ProveedorRepository proveedorRepository;

    @Autowired
    private ArticuloProveedorRepository articuloProveedorRepository;

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MovimientoInventarioRepository movimientoRepository;

    @Autowired
    private bo.edu.uagrm.nexomrp.auth.PasswordRecoveryTokenRepository recoveryTokenRepository;

    private Articulo materiaPrima;
    private Articulo productoTerminado;
    private Almacen almacenPrincipal;
    private String tokenReportes;
    private String tokenSinPermisos;
    private Long corridaIdGenerada;

    @BeforeEach
    void setUp() throws Exception {
        TenantContext.setTenantId(1L);
        movimientoRepository.deleteAll();
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll();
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
        // Otra clase con su propio contexto puede dejar enlaces de recuperación en la misma base en memoria: apuntan a
        // usuarios y, si quedan, no se pueden borrar. El orden de las clases cambia de una máquina a otra.
        recoveryTokenRepository.deleteAll();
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
        almacenPrincipal = almacen;

        // PT: Silla
        Articulo ptSilla = new Articulo(uPza, "PT-SILLA", "Silla Ergonómica", TipoArticulo.PRODUCTO_TERMINADO,
                OrigenArticulo.FABRICADO, 5, BigDecimal.valueOf(150));
        ptSilla.setLowLevelCode(0);
        ptSilla.setClasificacionAbc(ClasificacionAbc.A);
        ptSilla = articuloRepository.save(ptSilla);
        productoTerminado = ptSilla;

        // MP: Madera
        Articulo mpMadera = new Articulo(uPza, "MP-MADERA", "Madera Pino 2x2", TipoArticulo.MATERIA_PRIMA,
                OrigenArticulo.COMPRADO, 10, BigDecimal.valueOf(30));
        mpMadera.setLowLevelCode(1);
        mpMadera.setClasificacionAbc(ClasificacionAbc.B);
        mpMadera = articuloRepository.save(mpMadera);
        materiaPrima = mpMadera;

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
    void testQbeDevuelveTodasLasFilasParaQueElTableroNoCalculeSobreUnaMuestra() throws Exception {
        TenantContext.setTenantId(1L);
        UnidadMedida caja = unidadMedidaRepository.save(new UnidadMedida("Caja", "CJA"));
        for (int i = 0; i < 120; i++) {
            articuloRepository.save(new Articulo(caja, "QBE-" + i, "Artículo " + i, TipoArticulo.MATERIA_PRIMA,
                    OrigenArticulo.COMPRADO, 1, BigDecimal.ONE));
        }

        mockMvc.perform(post("/api/reportes/qbe/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "entidad": "ARTICULOS", "filtros": [], "pagina": 0, "tamano": 5000 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistros").value(122))
                .andExpect(jsonPath("$.filas.length()").value(122));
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
                .andExpect(jsonPath("$.sugerencias").isArray())
                // Sin proveedor de lenguaje configurado responde el intérprete local.
                .andExpect(jsonPath("$.motor").value("LOCAL"))
                .andExpect(jsonPath("$.entendido").value(true))
                .andExpect(jsonPath("$.consulta.filtros.length()").value(3));

        // Una frase sin relación con ninguna entidad no se convierte en una consulta inventada.
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"receta de cocina para el domingo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entendido").value(false));

        // El almacén se reconoce por la palabra que lo distingue, aunque venga en plural.
        TenantContext.setTenantId(1L);
        Almacen terminados = new Almacen("Almacén de Producto Terminado");
        terminados.setActivo(true);
        almacenRepository.save(terminados);
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"stock del almacén de terminados\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.entidad").value("INVENTARIO_STOCK"))
                .andExpect(jsonPath("$.consulta.filtros[0].valor").value("Almacén de Producto Terminado"));

        // Sin el modelo, el intérprete local también entiende lo que se dice hablando.
        record Frase(String texto, String entidad, String campo, String valor) { }
        for (Frase frase : List.of(
                new Frase("cuántos tornillos tenemos", "INVENTARIO_STOCK", "descripcionArticulo", "tornillo"),
                new Frase("nos queda pino", "INVENTARIO_STOCK", "descripcionArticulo", "pino"),
                new Frase("cuántas sillas nos pidieron", "LINEAS_PEDIDO", "descripcionArticulo", "silla"),
                new Frase("qué ajustes de inventario se hicieron este mes", "MOVIMIENTOS_INVENTARIO", "tipo", "AJUSTE"),
                new Frase("qué tengo que pedirle a los proveedores", "ORDENES_MRP", "tipoOrden", "COMPRA"),
                new Frase("artículos de clase A que se compran", "ARTICULOS", "clasificacionAbc", "A"),
                new Frase("quién me vende pino", "PROVEEDORES", "descripcionArticulo", "pino"),
                new Frase("qué pedidos hay que entregar en noviembre", "PEDIDOS_CLIENTE", "fechaComprometida",
                        java.time.LocalDate.now().getYear() + "-11-01"),
                new Frase("dame el plan maestro de este mes", "PLAN_MPS", "anio", String.valueOf(java.time.LocalDate.now().get(java.time.temporal.IsoFields.WEEK_BASED_YEAR))))) {
            mockMvc.perform(post("/api/reportes/qbe/interpretar")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"prompt\": \"" + frase.texto() + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.consulta.entidad").value(frase.entidad()))
                    .andExpect(jsonPath("$.consulta.filtros[?(@.campo == '" + frase.campo() + "')].valor")
                            .value(org.hamcrest.Matchers.hasItem(frase.valor())));
        }
    }

    @Test
    void testQbeEntidadesDeComprasProduccionLotesYListaDeMaterialesConsultanLaBase() throws Exception {
        // Cada entidad nueva arma un SQL válido, también con los campos calculados (atrasada, porRecibir).
        for (String consulta : List.of(
                "{\"entidad\": \"ORDENES_COMPRA\", \"filtros\": [{\"campo\": \"atrasada\", \"operador\": \"IGUAL\", \"valor\": \"true\"}, {\"campo\": \"total\", \"operador\": \"MAYOR_QUE\", \"valor\": \"10\"}]}",
                "{\"entidad\": \"LINEAS_COMPRA\", \"filtros\": [{\"campo\": \"porRecibir\", \"operador\": \"IGUAL\", \"valor\": \"true\"}, {\"campo\": \"pendiente\", \"operador\": \"MAYOR_QUE\", \"valor\": \"0\"}]}",
                "{\"entidad\": \"ORDENES_PRODUCCION\", \"filtros\": [{\"campo\": \"atrasada\", \"operador\": \"IGUAL\", \"valor\": \"false\"}], \"ordenCampo\": \"fechaEntrega\"}",
                "{\"entidad\": \"LOTES\", \"filtros\": [{\"campo\": \"fechaVencimiento\", \"operador\": \"ENTRE\", \"valor\": \"2026-01-01\", \"valorHasta\": \"2026-12-31\"}]}")) {
            mockMvc.perform(post("/api/reportes/qbe/consultar")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(consulta))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalRegistros").value(0));
        }
        mockMvc.perform(post("/api/reportes/qbe/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entidad\": \"LISTA_MATERIALES\", \"filtros\": [{\"campo\": \"producto\", \"operador\": \"CONTIENE\", \"valor\": \"silla\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistros").value(1))
                .andExpect(jsonPath("$.filas[0].componente").value("Madera Pino 2x2"));
    }

    @Test
    void testQbeEntiendeComprasProduccionLotesFechasYAgrupaciones() throws Exception {
        java.time.LocalDate hoy = java.time.LocalDate.now();
        record Frase(String texto, String entidad, String campo, String valor) { }
        for (Frase frase : List.of(
                new Frase("qué lleva la silla", "LISTA_MATERIALES", "producto", "silla"),
                new Frase("en qué productos se usa el pino", "LISTA_MATERIALES", "componente", "pino"),
                new Frase("órdenes de compra por aprobar", "ORDENES_COMPRA", "estado", "POR_APROBAR"),
                new Frase("qué compras están atrasadas", "ORDENES_COMPRA", "atrasada", "true"),
                new Frase("órdenes de compra de más de mil", "ORDENES_COMPRA", "total", "1000"),
                new Frase("qué falta recibir de madera", "LINEAS_COMPRA", "porRecibir", "true"),
                new Frase("qué falta recibir de madera", "LINEAS_COMPRA", "descripcionArticulo", "madera"),
                new Frase("órdenes de producción en proceso", "ORDENES_PRODUCCION", "estado", "EN_PROCESO"),
                new Frase("lotes por vencer", "LOTES", "fechaVencimiento", hoy.toString()),
                new Frase("movimientos de los últimos treinta días", "MOVIMIENTOS_INVENTARIO", "fecha", hoy.minusDays(30).toString()),
                new Frase("pedidos del 1 al 15 de noviembre", "PEDIDOS_CLIENTE", "fechaComprometida", hoy.getYear() + "-11-01"),
                new Frase("salidas desde el 3 de octubre", "MOVIMIENTOS_INVENTARIO", "fecha", hoy.getYear() + "-10-02"),
                new Frase("qué hay sin stock en el almacén principal", "INVENTARIO_STOCK", "nombreAlmacen", "Almacen Principal"),
                new Frase("qué materiales están agotados", "INVENTARIO_STOCK", "cantidadDisponible", "0"),
                new Frase("a cuánto compramos el barniz", "PROVEEDORES", "descripcionArticulo", "barniz"),
                new Frase("quién es el proveedor más barato de tornillos", "PROVEEDORES", "descripcionArticulo", "tornillo"),
                new Frase("qué producción está atrasada", "ORDENES_PRODUCCION", "atrasada", "true"),
                new Frase("órdenes de compra de más de cien unidades", "LINEAS_COMPRA", "cantidad", "100"))) {
            mockMvc.perform(post("/api/reportes/qbe/interpretar")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"prompt\": \"" + frase.texto() + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.entendido").value(true))
                    .andExpect(jsonPath("$.consulta.entidad").value(frase.entidad()))
                    .andExpect(jsonPath("$.consulta.filtros[?(@.campo == '" + frase.campo() + "')].valor")
                            .value(org.hamcrest.Matchers.hasItem(frase.valor())));
        }

        // "Por almacén" suma la cantidad; "cuántos ... por cliente" cuenta.
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"stock por almacén\"}"))
                .andExpect(jsonPath("$.consulta.entidad").value("INVENTARIO_STOCK"))
                .andExpect(jsonPath("$.consulta.agrupacion.campo").value("nombreAlmacen"))
                .andExpect(jsonPath("$.consulta.agrupacion.tipo").value("SUMA"))
                .andExpect(jsonPath("$.consulta.agrupacion.metrica").value("cantidadDisponible"))
                .andExpect(jsonPath("$.explicacion").value(org.hamcrest.Matchers.containsString("Agrupado por almacén, con la suma de cantidad disponible")));
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"total de salidas por almacén este mes\"}"))
                .andExpect(jsonPath("$.consulta.entidad").value("MOVIMIENTOS_INVENTARIO"))
                .andExpect(jsonPath("$.consulta.filtros[?(@.campo == 'nombreAlmacen')]").isEmpty())
                .andExpect(jsonPath("$.consulta.agrupacion.metrica").value("cantidad"));
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"compras por proveedor\"}"))
                .andExpect(jsonPath("$.consulta.entidad").value("ORDENES_COMPRA"))
                .andExpect(jsonPath("$.consulta.agrupacion.campo").value("proveedor"))
                .andExpect(jsonPath("$.consulta.agrupacion.metrica").value("total"));
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"cuántos pedidos hay por cliente\"}"))
                .andExpect(jsonPath("$.consulta.entidad").value("PEDIDOS_CLIENTE"))
                .andExpect(jsonPath("$.consulta.agrupacion.campo").value("cliente"))
                .andExpect(jsonPath("$.consulta.agrupacion.tipo").value("CONTEO"));

        // Una "receta" que no es de ningún producto de la empresa no se convierte en consulta.
        mockMvc.perform(post("/api/reportes/qbe/interpretar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\": \"receta de cocina para el domingo\"}"))
                .andExpect(jsonPath("$.entendido").value(false));
    }

    @Test
    void testAsistenteRespondeLasAgrupacionesEnPalabras() throws Exception {
        mockMvc.perform(post("/api/reportes/asistente-ia/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\": \"stock por almacén\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intencion").value("CONSULTA"))
                .andExpect(jsonPath("$.mensajeTexto").value(org.hamcrest.Matchers.containsString("1 grupo")))
                .andExpect(jsonPath("$.mensajeTexto").value(org.hamcrest.Matchers.containsString("Almacen Principal")))
                .andExpect(jsonPath("$.datos[0]['Nombre Almacén']").value("Almacen Principal"))
                .andExpect(jsonPath("$.datos[0]['Registros']").value(2));
    }

    @Test
    void testQbeSugerenciasYExportacionEnExcelYPdf() throws Exception {
        mockMvc.perform(get("/api/reportes/qbe/sugerencias")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[3]").value("Órdenes de compra planificadas"));

        String consulta = """
                { "entidad": "ARTICULOS", "filtros": [ { "campo": "origen", "operador": "IGUAL", "valor": "FABRICADO" } ] }
                """;
        mockMvc.perform(post("/api/reportes/qbe/exportar").param("formato", "xlsx")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consulta))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("spreadsheetml")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx")));
        mockMvc.perform(post("/api/reportes/qbe/exportar").param("formato", "pdf")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(consulta))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));
    }

    @Test
    void testGuardarConsultaQbeExigeNombre() throws Exception {
        mockMvc.perform(post("/api/reportes/qbe/consultas-guardadas")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"  \", \"entidad\": \"ARTICULOS\", \"configuracionJson\": \"{}\"}"))
                .andExpect(status().isBadRequest());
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

    private void registrarPrecioDeMateriaPrima(String precio) {
        TenantContext.setTenantId(1L);
        Proveedor proveedor = proveedorRepository.save(new Proveedor("Maderas de Prueba"));
        ArticuloProveedor oferta = new ArticuloProveedor(materiaPrima, proveedor, new BigDecimal(precio), 5);
        oferta.setEsPredeterminado(true);
        articuloProveedorRepository.save(oferta);
    }

    @Test
    void testValorDelInventarioUsaPrecioDeProveedorYBom() throws Exception {
        registrarPrecioDeMateriaPrima("12.50");
        TenantContext.setTenantId(1L);
        SettingsDtos.ParametroSistemaResponse original = settingsService.getConfiguracion();
        settingsService.updateConfiguracion(new SettingsDtos.UpdateParametroSistemaRequest(
                original.horizonteSemanas(), original.unidadTiempoDefecto(), "USD"));

        try {
            // Madera: 10 × 12,50 = 125. Silla: 1 silla = 2 maderas = 25, por 15 en stock = 375. Total: 500.
            mockMvc.perform(get("/api/reportes/catalogo/articulos-abc")
                            .header("Authorization", "Bearer " + tokenReportes))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.datos[?(@.codigo == 'MP-MADERA')].costoUnitario").value(12.5))
                    .andExpect(jsonPath("$.datos[?(@.codigo == 'MP-MADERA')].valorTotalEstimado").value(125.0))
                    .andExpect(jsonPath("$.datos[?(@.codigo == 'PT-SILLA')].costoUnitario").value(25.0))
                    .andExpect(jsonPath("$.datos[?(@.codigo == 'PT-SILLA')].valorTotalEstimado").value(375.0));

            mockMvc.perform(get("/api/reportes/catalogo/analitica/pareto-abc")
                            .header("Authorization", "Bearer " + tokenReportes))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.capitalTotalInventario").value(500.0))
                    .andExpect(jsonPath("$.moneda").value("USD"))
                    .andExpect(jsonPath("$.articulosSinCosto").value(0))
                    .andExpect(jsonPath("$.topArticulos[0].codigo").value("PT-SILLA"))
                    .andExpect(jsonPath("$.topArticulos[0].porcentajeAcumulado").value(75.0))
                    .andExpect(jsonPath("$.topArticulos[1].porcentajeAcumulado").value(100.0))
                    .andExpect(jsonPath("$.categorias[?(@.clase == 'A')].valorTotal").value(375.0));

            // El tablero y el reporte dan la misma cifra
            mockMvc.perform(get("/api/reportes/bi/dashboard")
                            .header("Authorization", "Bearer " + tokenReportes))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.kpis[?(@.clave == 'VALOR_INVENTARIO')].valor").value(500.0))
                    .andExpect(jsonPath("$.kpis[?(@.clave == 'VALOR_INVENTARIO')].unidad").value("USD"));
        } finally {
            TenantContext.setTenantId(1L);
            settingsService.updateConfiguracion(new SettingsDtos.UpdateParametroSistemaRequest(
                    original.horizonteSemanas(), original.unidadTiempoDefecto(), original.moneda()));
        }
    }

    @Test
    void testArticuloSinCostoNoSumaYSeAvisa() throws Exception {
        // Sin precio de la madera (un precio en cero es no haberlo registrado) tampoco se sabe cuánto cuesta
        // la silla: el valor queda en blanco, no en cero.
        registrarPrecioDeMateriaPrima("0");
        mockMvc.perform(get("/api/reportes/catalogo/articulos-abc")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].costoUnitario").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.datos[0].valorTotalEstimado").value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(get("/api/reportes/catalogo/analitica/pareto-abc")
                        .header("Authorization", "Bearer " + tokenReportes))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capitalTotalInventario").value(0.0))
                .andExpect(jsonPath("$.articulosSinCosto").value(2))
                .andExpect(jsonPath("$.topArticulos").isEmpty());

        // Las exportaciones no fallan con artículos sin costo
        for (String formato : List.of("xlsx", "pdf")) {
            mockMvc.perform(get("/api/reportes/catalogo/exportar")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .param("codigoReporte", "CATALOGO_ABC")
                            .param("formato", formato))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void testExportarPdfConCantidadesConDecimales() throws Exception {
        TenantContext.setTenantId(1L);
        for (Stock saldo : stockRepository.findAll()) {
            saldo.setCantidadDisponible(new BigDecimal("2.786"));
            stockRepository.save(saldo);
        }
        Long corrida = mrpService.ejecutarMrp(null).id();

        for (String reporte : List.of("inventario-proyectado", "faltantes-criticos")) {
            mockMvc.perform(get("/api/reportes/" + reporte + "/export")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .param("corridaId", corrida.toString())
                            .param("formato", "pdf"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("pdf")));
        }
    }

    @Test
    void testUnaSimulacionNoEsLaCorridaVigente() {
        Long empresa = 1L;
        bo.edu.uagrm.nexomrp.mrp.MrpCorrida oficial = corridaRepository.save(new bo.edu.uagrm.nexomrp.mrp.MrpCorrida(empresa, "OFICIAL-1",
                bo.edu.uagrm.nexomrp.mrp.TipoCorrida.OFICIAL, bo.edu.uagrm.nexomrp.mrp.EstadoCorrida.COMPLETADA, null));
        corridaRepository.save(new bo.edu.uagrm.nexomrp.mrp.MrpCorrida(empresa, "SIMULACION-1",
                bo.edu.uagrm.nexomrp.mrp.TipoCorrida.SIMULACION, bo.edu.uagrm.nexomrp.mrp.EstadoCorrida.COMPLETADA, null));

        assertEquals(oficial.getId(), corridaRepository.corridaVigente(empresa).orElseThrow().getId());
    }

    /** Una corrida con sus órdenes y una alerta, con una cantidad propia para saber de cuál sale cada fila. */
    private MrpCorrida corridaCon(String codigo, TipoCorrida tipo, EstadoCorrida estado, int ordenes, String cantidad) {
        TenantContext.setTenantId(1L);
        MrpCorrida corrida = corridaRepository.save(new MrpCorrida(1L, codigo, tipo, estado, null));
        Articulo articulo = articuloRepository.findAll().get(0);
        LocalDate hoy = LocalDate.now();
        for (int i = 0; i < ordenes; i++) {
            ordenRepository.save(new OrdenPlanificadaMrp(corrida, 1L, articulo, TipoOrdenMrp.COMPRA,
                    new BigDecimal(cantidad), hoy.plusWeeks(1), hoy, 1));
        }
        excepcionRepository.save(new MensajeExcepcionMrp(1L, corrida, articulo, "LEAD_TIME_VENCIDO", "Alerta de " + codigo));
        return corrida;
    }

    private String consultarQbe(String entidad, String filtros) throws Exception {
        return mockMvc.perform(post("/api/reportes/qbe/consultar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"entidad\": \"" + entidad + "\", \"filtros\": " + filtros + ", \"pagina\": 0, \"tamano\": 5000 }"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private int totalQbe(String entidad) throws Exception {
        return JsonPath.read(consultarQbe(entidad, "[]"), "$.totalRegistros");
    }

    private long ordenesDe(Long corrida) {
        TenantContext.setTenantId(1L);
        return ordenRepository.countByCorridaIdAndEmpresaId(corrida, 1L);
    }

    @Test
    void testQbeOrdenesYAlertasSoloDeLaCorridaVigente() throws Exception {
        long ordenesOficial = ordenesDe(corridaIdGenerada);
        assertTrue(ordenesOficial > 0, "La corrida de la preparación debe generar órdenes");
        int alertasOficial = totalQbe("EXCEPCIONES_MRP");

        // Una simulación o una corrida fallida posteriores no cambian lo vigente.
        corridaCon("SIMULACION-2", TipoCorrida.SIMULACION, EstadoCorrida.COMPLETADA, 3, "7");
        corridaCon("FALLIDA-2", TipoCorrida.OFICIAL, EstadoCorrida.FALLIDA, 4, "8");
        assertEquals(ordenesOficial, totalQbe("ORDENES_MRP"));
        assertEquals(alertasOficial, totalQbe("EXCEPCIONES_MRP"));

        // Una oficial nueva reemplaza a la anterior: el total y cada fila son solo suyos, también al filtrar.
        corridaCon("OFICIAL-2", TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, 5, "9");
        String ordenes = consultarQbe("ORDENES_MRP", "[]");
        assertEquals(Integer.valueOf(5), JsonPath.read(ordenes, "$.totalRegistros"));
        List<Number> cantidades = JsonPath.read(ordenes, "$.filas[*].cantidadSugerida");
        assertEquals(5, cantidades.size());
        cantidades.forEach(c -> assertEquals(0, new BigDecimal(c.toString()).compareTo(new BigDecimal("9"))));

        String compras = "[{ \"campo\": \"tipoOrden\", \"operador\": \"IGUAL\", \"valor\": \"COMPRA\" }]";
        String produccion = compras.replace("COMPRA", "PRODUCCION");
        assertEquals(Integer.valueOf(5), JsonPath.read(consultarQbe("ORDENES_MRP", compras), "$.totalRegistros"));
        assertEquals(Integer.valueOf(0), JsonPath.read(consultarQbe("ORDENES_MRP", produccion), "$.totalRegistros"));

        String alertas = consultarQbe("EXCEPCIONES_MRP", "[]");
        assertEquals(Integer.valueOf(1), JsonPath.read(alertas, "$.totalRegistros"));
        assertEquals("Alerta de OFICIAL-2", JsonPath.read(alertas, "$.filas[0].mensaje"));

        // La descarga trae las mismas filas que la pantalla: los títulos y cinco órdenes.
        String csv = mockMvc.perform(post("/api/reportes/qbe/exportar").param("formato", "csv")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"entidad\": \"ORDENES_MRP\", \"filtros\": [] }"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(6, csv.strip().split("\\R").length);
    }

    @Test
    void testQbeUsaLaMismaCorridaQueLosDemasReportes() throws Exception {
        // El Catálogo y el tablero eligen por fecha de ejecución; las consultas no pueden contar de otra corrida.
        TenantContext.setTenantId(1L);
        MrpCorrida masReciente = corridaRepository.findById(corridaIdGenerada).orElseThrow();
        masReciente.setFechaEjecucion(Instant.now().plus(1, ChronoUnit.DAYS));
        corridaRepository.save(masReciente);
        corridaCon("OFICIAL-ANTERIOR", TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, 5, "9");

        TenantContext.setTenantId(1L);
        assertEquals(corridaIdGenerada, corridaRepository.corridaVigente(1L).orElseThrow().getId());
        assertTrue(ordenesDe(corridaIdGenerada) != 5, "Las dos corridas deben tener cantidades distintas");
        assertEquals(ordenesDe(corridaIdGenerada), totalQbe("ORDENES_MRP"));
    }

    @Test
    void testQbeSinOficialCuentaLaSimulacionYSinCorridasNoHayOrdenes() throws Exception {
        TenantContext.setTenantId(1L);
        ordenRepository.deleteAll();
        matrizRepository.deleteAll();
        excepcionRepository.deleteAll();
        corridaRepository.deleteAll();
        assertEquals(0, totalQbe("ORDENES_MRP"));
        assertEquals(0, totalQbe("EXCEPCIONES_MRP"));

        corridaCon("SIMULACION-UNICA", TipoCorrida.SIMULACION, EstadoCorrida.COMPLETADA, 3, "7");
        assertEquals(3, totalQbe("ORDENES_MRP"));
        assertEquals(1, totalQbe("EXCEPCIONES_MRP"));
    }

    @Test
    void testQbeLaCorridaDeOtraEmpresaNoCambiaLaVigente() throws Exception {
        long ordenesOficial = ordenesDe(corridaIdGenerada);
        TenantContext.setTenantId(2L);
        corridaRepository.save(new MrpCorrida(2L, "OTRA-EMPRESA", TipoCorrida.OFICIAL, EstadoCorrida.COMPLETADA, null));
        try {
            assertEquals(ordenesOficial, totalQbe("ORDENES_MRP"));
        } finally {
            TenantContext.setTenantId(2L);
            corridaRepository.deleteAll();
            TenantContext.setTenantId(1L);
        }
    }

    @Test
    void testExportarKardexDesdeLaWebTraeSusColumnas() throws Exception {
        // La web lo llama KARDEX_MOVIMIENTOS; sin este caso salía un archivo sin datos.
        MvcResult res = mockMvc.perform(get("/api/reportes/catalogo/exportar")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .param("codigoReporte", "KARDEX_MOVIMIENTOS")
                        .param("formato", "xlsx"))
                .andExpect(status().isOk())
                .andReturn();
        try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                new java.io.ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
            assertEquals("Fecha", libro.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
        }
    }

    /** El catálogo ofrece estos filtros: la descarga traía todos los almacenes y artículos aunque se pidiera uno. */
    @Test
    void testExportarKardexRespetaAlmacenYArticulo() throws Exception {
        TenantContext.setTenantId(1L);
        Almacen secundario = new Almacen("Almacen Secundario");
        secundario.setActivo(true);
        secundario = almacenRepository.save(secundario);
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase("lucia@nexomrp.com").orElseThrow();
        // Un movimiento por cada cruce de almacén y artículo: el motivo dice cuál es cada fila.
        movimientoRepository.saveAll(List.of(
                new MovimientoInventario(productoTerminado, almacenPrincipal, usuario, null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(5), "MOTIVOPS"),
                new MovimientoInventario(materiaPrima, almacenPrincipal, usuario, null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(7), "MOTIVOPM"),
                new MovimientoInventario(productoTerminado, secundario, usuario, null, TipoMovimiento.SALIDA, BigDecimal.valueOf(3), "MOTIVOSS"),
                new MovimientoInventario(materiaPrima, secundario, usuario, null, TipoMovimiento.ENTRADA, BigDecimal.valueOf(9), "MOTIVOSM")));

        String principal = almacenPrincipal.getId().toString();
        String otro = secundario.getId().toString();
        String silla = productoTerminado.getId().toString();
        String madera = materiaPrima.getId().toString();
        Set<String> todos = Set.of("MOTIVOPS", "MOTIVOPM", "MOTIVOSS", "MOTIVOSM");
        Map<Map<String, String>, Set<String>> casos = Map.of(
                Map.of(), todos,
                Map.of("almacenId", ""), todos,
                Map.of("almacenId", principal), Set.of("MOTIVOPS", "MOTIVOPM"),
                Map.of("almacenId", otro), Set.of("MOTIVOSS", "MOTIVOSM"),
                Map.of("articuloId", silla), Set.of("MOTIVOPS", "MOTIVOSS"),
                Map.of("almacenId", otro, "articuloId", madera), Set.of("MOTIVOSM"),
                Map.of("almacenId", otro, "tipoMovimiento", "SALIDA"), Set.of("MOTIVOSS"),
                Map.of("almacenId", "999999"), Set.of());

        Pattern motivo = Pattern.compile("MOTIVO[PS][SM]");
        for (String codigo : List.of("KARDEX_VALORIZADO", "KARDEX_MOVIMIENTOS")) {
            for (var caso : casos.entrySet()) {
                List<String> enExcel = columnaDelExcel(descargar(codigo, "xlsx", caso.getKey()), 6);
                assertEquals(caso.getValue(), new HashSet<>(enExcel), codigo + " Excel " + caso.getKey());
                assertEquals(caso.getValue().size(), enExcel.size(), codigo + " Excel, filas de más " + caso.getKey());
                assertEquals(caso.getValue(), encontradosEnPdf(descargar(codigo, "pdf", caso.getKey()), motivo),
                        codigo + " PDF " + caso.getKey());
            }
        }
    }

    @Test
    void testExportarKardexConAlmacenDeOtraEmpresaNoTraeSusMovimientos() throws Exception {
        TenantContext.setTenantId(1L);
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase("lucia@nexomrp.com").orElseThrow();

        TenantContext.setTenantId(2L);
        Articulo ajeno = articuloRepository.save(new Articulo(productoTerminado.getUnidadMedida(), "AJENO-1", "Artículo de otra empresa",
                TipoArticulo.MATERIA_PRIMA, OrigenArticulo.COMPRADO, 1, BigDecimal.ONE));
        Almacen almacenAjeno = new Almacen("Almacen de otra empresa");
        almacenAjeno.setActivo(true);
        almacenAjeno = almacenRepository.save(almacenAjeno);
        movimientoRepository.save(new MovimientoInventario(ajeno, almacenAjeno, usuario, null,
                TipoMovimiento.ENTRADA, BigDecimal.TEN, "MOTIVOAJENO"));
        Map<String, String> filtros = Map.of("almacenId", almacenAjeno.getId().toString());

        try {
            assertEquals(List.of(), columnaDelExcel(descargar("KARDEX_MOVIMIENTOS", "xlsx", filtros), 6));
            assertEquals(Set.of(), encontradosEnPdf(descargar("KARDEX_MOVIMIENTOS", "pdf", filtros), Pattern.compile("MOTIVOAJENO")));
        } finally {
            TenantContext.setTenantId(2L);
            movimientoRepository.deleteAll();
            almacenRepository.deleteAll();
            articuloRepository.deleteAll();
        }
    }

    /** El mismo caso del Kárdex: el catálogo ofrece el artículo, y la descarga del plan maestro traía todos. */
    @Test
    void testExportarMpsRespetaElArticulo() throws Exception {
        TenantContext.setTenantId(1L);
        WeekFields iso = WeekFields.ISO;
        LocalDate lunes = LocalDate.now().with(iso.dayOfWeek(), 1).plusWeeks(1);
        int semana = lunes.get(iso.weekOfWeekBasedYear());
        int anio = lunes.get(iso.weekBasedYear());
        Articulo mesa = articuloRepository.save(new Articulo(productoTerminado.getUnidadMedida(), "PT-MESA", "Mesa de Comedor",
                TipoArticulo.PRODUCTO_TERMINADO, OrigenArticulo.FABRICADO, 5, BigDecimal.valueOf(300)));
        mpsRepository.save(new PlanMaestroProduccion(1L, mesa, semana, anio, BigDecimal.valueOf(20)));
        mpsRepository.save(new PlanMaestroProduccion(1L, mesa, semana, anio + 1, BigDecimal.valueOf(25)));

        String idMesa = mesa.getId().toString();
        String idSilla = productoTerminado.getId().toString();
        String siguiente = String.valueOf(anio + 1);
        Map<Map<String, String>, List<String>> casos = Map.of(
                Map.of("anio", String.valueOf(anio)), List.of("PT-MESA", "PT-SILLA"),
                Map.of("articuloId", idMesa), List.of("PT-MESA", "PT-MESA"),
                Map.of("articuloId", idSilla), List.of("PT-SILLA"),
                Map.of("articuloId", idMesa, "anio", siguiente), List.of("PT-MESA"),
                Map.of("articuloId", idSilla, "anio", siguiente), List.of());

        Pattern codigo = Pattern.compile("PT-(MESA|SILLA)");
        for (var caso : casos.entrySet()) {
            List<String> enExcel = columnaDelExcel(descargar("MPS_CUMPLIMIENTO", "xlsx", caso.getKey()), 2);
            enExcel.sort(null);
            assertEquals(caso.getValue(), enExcel, "MPS Excel " + caso.getKey());
            assertEquals(new HashSet<>(caso.getValue()), encontradosEnPdf(descargar("MPS_CUMPLIMIENTO", "pdf", caso.getKey()), codigo),
                    "MPS PDF " + caso.getKey());
        }
    }

    /** La consulta en pantalla responde 400 a estos valores: la descarga no puede responder 500 ni ignorarlos. */
    @Test
    void testExportarConFiltroQueNoEsNumeroResponde400() throws Exception {
        Map<String, List<String>> filtrosPorReporte = Map.of(
                "KARDEX_MOVIMIENTOS", List.of("almacenId", "articuloId"),
                "MPS_CUMPLIMIENTO", List.of("articuloId", "anio"));
        for (var reporte : filtrosPorReporte.entrySet()) {
            for (String filtro : reporte.getValue()) {
                for (String formato : List.of("xlsx", "pdf")) {
                    mockMvc.perform(get("/api/reportes/catalogo/exportar")
                                    .header("Authorization", "Bearer " + tokenReportes)
                                    .param("codigoReporte", reporte.getKey())
                                    .param("formato", formato)
                                    .param(filtro, "abc"))
                            .andExpect(status().isBadRequest())
                            .andExpect(jsonPath("$.message").value("Revisa los filtros del reporte: \"abc\" no es un número."));
                }
            }
        }
    }

    private byte[] descargar(String codigoReporte, String formato, Map<String, String> filtros) throws Exception {
        var peticion = get("/api/reportes/catalogo/exportar")
                .header("Authorization", "Bearer " + tokenReportes)
                .param("codigoReporte", codigoReporte)
                .param("formato", formato);
        filtros.forEach((nombre, valor) -> peticion.param(nombre, valor));
        return mockMvc.perform(peticion)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
    }

    private static List<String> columnaDelExcel(byte[] archivo, int columna) throws Exception {
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(archivo))) {
            Sheet hoja = libro.getSheetAt(0);
            List<String> valores = new ArrayList<>();
            for (int fila = 1; fila <= hoja.getLastRowNum(); fila++) {
                valores.add(hoja.getRow(fila).getCell(columna).getStringCellValue());
            }
            return valores;
        }
    }

    private static Set<String> encontradosEnPdf(byte[] archivo, Pattern buscado) throws Exception {
        try (PdfReader lector = new PdfReader(archivo)) {
            PdfTextExtractor extractor = new PdfTextExtractor(lector);
            StringBuilder texto = new StringBuilder();
            for (int pagina = 1; pagina <= lector.getNumberOfPages(); pagina++) {
                texto.append(extractor.getTextFromPage(pagina)).append('\n');
            }
            return buscado.matcher(texto).results().map(MatchResult::group).collect(Collectors.toSet());
        }
    }

    @Test
    void testFiltroDeClaseEnCatalogoYSoloActivosAlExportar() throws Exception {
        mockMvc.perform(get("/api/reportes/catalogo/articulos-abc")
                        .header("Authorization", "Bearer " + tokenReportes)
                        .param("clasificacionAbc", "A"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRegistros").value(1))
                .andExpect(jsonPath("$.datos[0].codigo").value("PT-SILLA"));

        TenantContext.setTenantId(1L);
        materiaPrima.setActivo(false);
        articuloRepository.save(materiaPrima);
        for (var caso : java.util.Map.of("true", 2, "false", 3).entrySet()) {
            MvcResult res = mockMvc.perform(get("/api/reportes/catalogo/exportar")
                            .header("Authorization", "Bearer " + tokenReportes)
                            .param("codigoReporte", "CATALOGO_ABC")
                            .param("formato", "xlsx")
                            .param("soloActivos", caso.getKey()))
                    .andExpect(status().isOk())
                    .andReturn();
            try (var libro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                    new java.io.ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
                // Encabezado y filas
                assertEquals(caso.getValue(), libro.getSheetAt(0).getPhysicalNumberOfRows());
            }
        }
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
        movimientoRepository.deleteAll();
        articuloProveedorRepository.deleteAll();
        proveedorRepository.deleteAll();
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
    }
    @AfterEach
    void limpiarTenantContextTest() {
        TenantContext.clear();
    }

}
