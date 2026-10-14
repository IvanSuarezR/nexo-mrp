package bo.edu.uagrm.nexomrp.reports;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.mrp.MrpCorrida;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.FaltanteCriticoItem;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.InventarioProyectadoReportResponse;

@RestController
@RequestMapping("/api/reportes")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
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
}
