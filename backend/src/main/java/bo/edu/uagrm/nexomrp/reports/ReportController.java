package bo.edu.uagrm.nexomrp.reports;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.AsistenteIaConsultaResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.BiDashboardResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.InventarioProyectadoReportResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeInterpretacionResponse;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeResultadoResponse;

@RestController
@RequestMapping("/api/reportes")
public class ReportController {

    private final ReportService reportService;
    private final QbeReportService qbeReportService;
    private final BiReportService biReportService;
    private final AsistenteIaReportService asistenteIaReportService;

    public ReportController(
            ReportService reportService,
            QbeReportService qbeReportService,
            BiReportService biReportService,
            AsistenteIaReportService asistenteIaReportService) {
        this.reportService = reportService;
        this.qbeReportService = qbeReportService;
        this.biReportService = biReportService;
        this.asistenteIaReportService = asistenteIaReportService;
    }

    @GetMapping("/inventario-proyectado")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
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
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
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
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR') or hasRole('SUPER_ADMIN')")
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
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR') or hasRole('SUPER_ADMIN')")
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
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<QbeEntidadMetadato>> obtenerMetadatosQbe() {
        return ResponseEntity.ok(qbeReportService.getMetadatos());
    }

    @PostMapping("/qbe/consultar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<QbeResultadoResponse> ejecutarConsultaQbe(@RequestBody QbeConsultaRequest request) {
        return ResponseEntity.ok(qbeReportService.ejecutarConsulta(request));
    }

    @PostMapping("/qbe/interpretar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<QbeInterpretacionResponse> interpretarConsultaQbe(@RequestBody QbeInterpretacionRequest request) {
        return ResponseEntity.ok(qbeReportService.interpretarLenguajeNatural(request));
    }

    @PostMapping("/qbe/exportar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_EXPORTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<byte[]> exportarConsultaQbeCsv(@RequestBody QbeConsultaRequest request) {
        byte[] csv = qbeReportService.exportarCsv(request);
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(Instant.now().atZone(java.time.ZoneOffset.UTC));
        String filename = String.format("Consulta_QBE_%s_%s.csv", request.entidad(), timestamp);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .body(csv);
    }

    // =========================================================================
    // Endpoints Nivel 3: Tablero Analítico y Business Intelligence (BI)
    // =========================================================================

    @GetMapping("/bi/dashboard")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<BiDashboardResponse> obtenerDashboardBi() {
        return ResponseEntity.ok(biReportService.obtenerDashboardBi());
    }

    // =========================================================================
    // Endpoints Nivel 4: Asistente de Reportes por Voz & IA
    // =========================================================================

    @PostMapping("/asistente-ia/consultar")
    @PreAuthorize("hasAuthority('PERMISO_REPORTES_CONSULTAR') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<AsistenteIaConsultaResponse> consultarAsistenteIa(@RequestBody AsistenteIaConsultaRequest request) {
        return ResponseEntity.ok(asistenteIaReportService.procesarConsulta(request));
    }
}

