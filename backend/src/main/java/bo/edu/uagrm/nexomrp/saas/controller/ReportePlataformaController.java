package bo.edu.uagrm.nexomrp.saas.controller;

import java.time.LocalDate;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.saas.dto.SaasDtos.ReportePlataformaResponse;
import bo.edu.uagrm.nexomrp.saas.service.ReportePlataformaService;
import bo.edu.uagrm.nexomrp.saas.service.ReportePlataformaService.Filtro;

/** Reportes generales del SaaS: exclusivos del Super Admin. */
@RestController
@RequestMapping("/api/saas/superadmin/reporte")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class ReportePlataformaController {

    private final ReportePlataformaService reportePlataformaService;

    public ReportePlataformaController(ReportePlataformaService reportePlataformaService) {
        this.reportePlataformaService = reportePlataformaService;
    }

    @GetMapping
    public ReportePlataformaResponse resumen(
            @RequestParam(required = false) String plan,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String texto) {
        return reportePlataformaService.resumen(new Filtro(plan, estado, texto));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(
            @RequestParam(defaultValue = "xlsx") String formato,
            @RequestParam(required = false) String plan,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String texto) {
        Filtro filtro = new Filtro(plan, estado, texto);
        boolean pdf = "pdf".equalsIgnoreCase(formato);
        byte[] contenido = pdf ? reportePlataformaService.exportarPdf(filtro) : reportePlataformaService.exportarExcel(filtro);
        String archivo = "reporte-plataforma-" + LocalDate.now() + (pdf ? ".pdf" : ".xlsx");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + archivo + "\"")
                .contentType(pdf
                        ? MediaType.APPLICATION_PDF
                        : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(contenido);
    }
}
