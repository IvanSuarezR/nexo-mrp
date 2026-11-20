package bo.edu.uagrm.nexomrp.reports;

import java.security.Principal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaCarteraPedidosDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaInventarioEvolucionDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaKardexFlujoDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaMpsCumplimientoDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AnaliticaParetoAbcDto;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ArticuloAbcReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiDashboardResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.CatalogoReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ConsultaQbeGuardadaItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.GuardarConsultaQbeRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.InventarioProyectadoReportResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.KardexMovimientoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.MpsCumplimientoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.PedidoClienteReporteItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeResultadoResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.ReportePaginadoResponse;

@RestController
@RequestMapping("/api/reportes")
public class ReportController {

    private final ReportService reportService;
    private final QbeReportService qbeReportService;
    private final BiReportService biReportService;
    private final AsistenteIaReportService asistenteIaReportService;
    private final CatalogoReportesService catalogoReportesService;
    private final KpiService kpiService;

    public ReportController(
            ReportService reportService,
            QbeReportService qbeReportService,
            BiReportService biReportService,
            AsistenteIaReportService asistenteIaReportService,
            CatalogoReportesService catalogoReportesService,
            KpiService kpiService) {
        this.reportService = reportService;
        this.qbeReportService = qbeReportService;
        this.biReportService = biReportService;
        this.asistenteIaReportService = asistenteIaReportService;
        this.catalogoReportesService = catalogoReportesService;
        this.kpiService = kpiService;
    }

    @GetMapping("/inventario-proyectado")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<InventarioProyectadoReportResponse> obtenerInventarioProyectado(
            @RequestParam(required = false) Long corridaId,
            @RequestParam(required = false) String clasificacionAbc,
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return ResponseEntity.ok(reportService.obtenerInventarioProyectado(
                corridaId, clasificacionAbc, origen, page, size));
    }

    @GetMapping("/faltantes-criticos")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<FaltanteCriticoItem>> obtenerFaltantesCriticos(
            @RequestParam(required = false) Long corridaId,
            @RequestParam(required = false) String clasificacionAbc,
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return ResponseEntity.ok(reportService.obtenerFaltantesCriticos(
                corridaId, clasificacionAbc, origen, page, size));
    }

    @GetMapping("/inventario-proyectado/export")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR')")
    public ResponseEntity<byte[]> exportarInventarioProyectado(
            @RequestParam(required = false) Long corridaId,
            @RequestParam(defaultValue = "xlsx") String formato,
            @RequestParam(required = false) String clasificacionAbc,
            @RequestParam(required = false) String origen) {

        MrpCorrida corrida = reportService.resolveCorrida(corridaId);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(Instant.now().atZone(java.time.ZoneOffset.UTC));

        byte[] contenido;
        String contentType;
        String extension;

        if ("pdf".equalsIgnoreCase(formato)) {
            contenido = reportService.exportarInventarioProyectadoPdf(corrida.getId(), clasificacionAbc, origen);
            contentType = MediaType.APPLICATION_PDF_VALUE;
            extension = "pdf";
        } else {
            contenido = reportService.exportarInventarioProyectadoExcel(corrida.getId(), clasificacionAbc, origen);
            contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            extension = "xlsx";
        }

        String filename = String.format("Inventario_Proyectado_Corrida_%d_%s.%s", corrida.getId(), timestamp, extension);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(contenido);
    }

    @GetMapping("/faltantes-criticos/export")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR')")
    public ResponseEntity<byte[]> exportarFaltantesCriticos(
            @RequestParam(required = false) Long corridaId,
            @RequestParam(defaultValue = "pdf") String formato,
            @RequestParam(required = false) String clasificacionAbc,
            @RequestParam(required = false) String origen) {

        MrpCorrida corrida = reportService.resolveCorrida(corridaId);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(Instant.now().atZone(java.time.ZoneOffset.UTC));

        byte[] contenido;
        String contentType;
        String extension;

        if ("xlsx".equalsIgnoreCase(formato) || "excel".equalsIgnoreCase(formato)) {
            contenido = reportService.exportarFaltantesCriticosExcel(corrida.getId(), clasificacionAbc, origen);
            contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            extension = "xlsx";
        } else {
            contenido = reportService.exportarFaltantesCriticosPdf(corrida.getId(), clasificacionAbc, origen);
            contentType = MediaType.APPLICATION_PDF_VALUE;
            extension = "pdf";
        }

        String filename = String.format("Faltantes_Criticos_Corrida_%d_%s.%s", corrida.getId(), timestamp, extension);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(contenido);
    }

    // =========================================================================
    // Endpoints Nivel 2: Consultas Dinámicas QBE (Query By Example)
    // =========================================================================

    @GetMapping("/qbe/metadatos")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<QbeEntidadMetadato>> obtenerMetadatosQbe() {
        return ResponseEntity.ok(qbeReportService.getMetadatos());
    }

    @PostMapping("/qbe/consultar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<QbeResultadoResponse> ejecutarConsultaQbe(@RequestBody QbeConsultaRequest request) {
        return ResponseEntity.ok(qbeReportService.ejecutarConsulta(request));
    }

    @PostMapping("/qbe/interpretar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<QbeInterpretacionResponse> interpretarConsultaQbe(@RequestBody QbeInterpretacionRequest request) {
        return ResponseEntity.ok(qbeReportService.interpretarLenguajeNatural(request));
    }

    @GetMapping("/qbe/sugerencias")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<String>> sugerenciasQbe() {
        return ResponseEntity.ok(qbeReportService.sugerencias());
    }

    /** Exporta la consulta en csv (por defecto), xlsx o pdf. */
    @PostMapping("/qbe/exportar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR')")
    public ResponseEntity<byte[]> exportarConsultaQbe(
            @RequestBody QbeConsultaRequest request,
            @RequestParam(name = "formato", defaultValue = "csv") String formato) {
        QbeReportService.ArchivoQbe archivo = qbeReportService.exportar(request, formato);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(Instant.now().atZone(java.time.ZoneOffset.UTC));
        String filename = String.format("Consulta_QBE_%s_%s.%s", request.entidad(), timestamp, archivo.extension());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, archivo.tipoContenido())
                .body(archivo.contenido());
    }

    // =========================================================================
    // Endpoints Nivel 3: Tablero Analítico y Business Intelligence (BI)
    // =========================================================================

    @GetMapping("/bi/dashboard")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<BiDashboardResponse> obtenerDashboardBi() {
        return ResponseEntity.ok(biReportService.obtenerDashboardBi());
    }

    /** HU-39: rotación, nivel de servicio, cumplimiento de proveedores y producción a tiempo (últimos 90 días). */
    @GetMapping("/kpis")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public KpiService.KpisResponse kpis() {
        return kpiService.calcular();
    }

    // =========================================================================
    // Endpoints Nivel 4: Asistente de Reportes por Voz & IA
    // =========================================================================

    @PostMapping("/asistente-ia/consultar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AsistenteIaConsultaResponse> consultarAsistenteIa(@RequestBody AsistenteIaConsultaRequest request) {
        return ResponseEntity.ok(asistenteIaReportService.procesarConsulta(request));
    }

    // =========================================================================
    // Endpoints SpE-25: Catálogo de Reportes Generales con Filtros y Paginación
    // =========================================================================

    @GetMapping("/catalogo")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<CatalogoReporteItem>> obtenerCatalogoReportes() {
        return ResponseEntity.ok(catalogoReportesService.obtenerCatalogo());
    }

    @GetMapping("/catalogo/kardex-movimientos")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<ReportePaginadoResponse<KardexMovimientoItem>> obtenerReporteKardex(
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false) String tipoMovimiento,
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {

        return ResponseEntity.ok(catalogoReportesService.obtenerKardexMovimientos(
                almacenId, articuloId, tipoMovimiento, fechaInicio, fechaFin, page, size));
    }

    @GetMapping("/catalogo/articulos-abc")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<ReportePaginadoResponse<ArticuloAbcReporteItem>> obtenerReporteArticulosAbc(
            @RequestParam(required = false) String clasificacionAbc,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String origen,
            @RequestParam(required = false) Boolean soloActivos,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {

        return ResponseEntity.ok(catalogoReportesService.obtenerArticulosAbc(
                clasificacionAbc, tipo, origen, soloActivos, page, size));
    }

    @GetMapping("/catalogo/mps-cumplimiento")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<ReportePaginadoResponse<MpsCumplimientoItem>> obtenerReporteMps(
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {

        return ResponseEntity.ok(catalogoReportesService.obtenerMpsCumplimiento(
                anio, articuloId, page, size));
    }

    @GetMapping("/catalogo/pedidos-clientes")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<ReportePaginadoResponse<PedidoClienteReporteItem>> obtenerReportePedidos(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {

        return ResponseEntity.ok(catalogoReportesService.obtenerPedidosClientes(
                estado, cliente, page, size));
    }

    // =========================================================================
    // Endpoints Analíticos para Gráficas y Soporte a la Toma de Decisiones
    // =========================================================================

    @GetMapping("/catalogo/analitica/inventario")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AnaliticaInventarioEvolucionDto> obtenerAnaliticaInventario(
            @RequestParam(required = false) Long corridaId,
            @RequestParam(required = false) Long articuloId,
            @RequestParam(required = false, defaultValue = "12") Integer horizonte) {

        return ResponseEntity.ok(catalogoReportesService.obtenerAnaliticaInventario(
                corridaId, articuloId, horizonte));
    }

    @GetMapping("/catalogo/analitica/pareto-abc")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AnaliticaParetoAbcDto> obtenerAnaliticaParetoAbc() {
        return ResponseEntity.ok(catalogoReportesService.obtenerAnaliticaParetoAbc());
    }

    @GetMapping("/catalogo/analitica/mps-cumplimiento")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AnaliticaMpsCumplimientoDto> obtenerAnaliticaMps(
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Long articuloId) {

        return ResponseEntity.ok(catalogoReportesService.obtenerAnaliticaMps(anio, articuloId));
    }

    @GetMapping("/catalogo/analitica/kardex-flujo")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AnaliticaKardexFlujoDto> obtenerAnaliticaKardexFlujo(
            @RequestParam(required = false) Long almacenId,
            @RequestParam(required = false) String fechaInicio,
            @RequestParam(required = false) String fechaFin) {

        return ResponseEntity.ok(catalogoReportesService.obtenerAnaliticaKardexFlujo(
                almacenId, fechaInicio, fechaFin));
    }

    @GetMapping("/catalogo/analitica/pedidos-servicio")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<AnaliticaCarteraPedidosDto> obtenerAnaliticaCarteraPedidos() {
        return ResponseEntity.ok(catalogoReportesService.obtenerAnaliticaCarteraPedidos());
    }

    @GetMapping("/catalogo/exportar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR')")
    public ResponseEntity<byte[]> exportarReporteGeneral(
            @RequestParam String codigoReporte,
            @RequestParam(defaultValue = "xlsx") String formato,
            @RequestParam Map<String, String> todosFiltros) {

        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(Instant.now().atZone(java.time.ZoneOffset.UTC));
        byte[] contenido;
        String contentType;
        String extension;

        if ("pdf".equalsIgnoreCase(formato)) {
            contenido = catalogoReportesService.exportarReporteGeneralPdf(codigoReporte, todosFiltros);
            contentType = MediaType.APPLICATION_PDF_VALUE;
            extension = "pdf";
        } else {
            contenido = catalogoReportesService.exportarReporteGeneralExcel(codigoReporte, todosFiltros);
            contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            extension = "xlsx";
        }

        String filename = String.format("Reporte_%s_%s.%s", codigoReporte, timestamp, extension);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .body(contenido);
    }

    // =========================================================================
    // Endpoints SpE-26: Guardar y Reutilizar Consultas Dinámicas QBE
    // =========================================================================

    @GetMapping("/qbe/consultas-guardadas")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<List<ConsultaQbeGuardadaItem>> listarConsultasQbeGuardadas() {
        return ResponseEntity.ok(catalogoReportesService.listarConsultasGuardadas());
    }

    @PostMapping("/qbe/consultas-guardadas")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<ConsultaQbeGuardadaItem> guardarConsultaQbe(
            @RequestBody GuardarConsultaQbeRequest request, Principal principal) {
        String email = principal != null ? principal.getName() : "sistema";
        return ResponseEntity.ok(catalogoReportesService.guardarConsulta(request, email));
    }

    @DeleteMapping("/qbe/consultas-guardadas/{id}")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR')")
    public ResponseEntity<Void> eliminarConsultaQbe(@PathVariable Long id) {
        catalogoReportesService.eliminarConsultaGuardada(id);
        return ResponseEntity.noContent().build();
    }
}

