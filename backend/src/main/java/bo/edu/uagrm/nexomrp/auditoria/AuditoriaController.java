package bo.edu.uagrm.nexomrp.auditoria;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.FiltroBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.PaginaBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.VerificacionResponse;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;

/**
 * Consulta y verificación de la bitácora (HU-50). El Admin ve la cadena de su empresa; el Super Admin,
 * la de la plataforma. Estas consultas también quedan registradas.
 */
@RestController
@RequestMapping("/api/auditoria")
@PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @GetMapping
    public PaginaBitacora consultar(
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) String operacion,
            @RequestParam(required = false) String ip,
            @RequestParam(required = false) String resultado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return auditoriaService.consultar(cadenaDelUsuario(),
                new FiltroBitacora(usuario, operacion, ip, resultado, desde, hasta), pagina, tamano);
    }

    @GetMapping("/verificar")
    public VerificacionResponse verificar() {
        return auditoriaService.verificar(cadenaDelUsuario());
    }

    /** Empresa del Admin, o {@code null} (cadena de la plataforma) para el Super Admin. */
    private Long cadenaDelUsuario() {
        return TenantContext.isSuperAdmin() ? null : TenantContext.requireTenantId();
    }
}
