package bo.edu.uagrm.nexomrp.auditoria;

import java.security.Principal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.CajaNegraResponse;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.DesbloqueoRequest;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.FiltroBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.PaginaBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.PaseResponse;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.VerificacionResponse;
import bo.edu.uagrm.nexomrp.auditoria.PaseBitacora.BitacoraBloqueadaException;
import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import jakarta.validation.Valid;

/**
 * Consulta y verificación de la bitácora (HU-50). El Admin ve la cadena de su empresa; el Super Admin,
 * la de la plataforma y, después de abrirlas con la clave de la bitácora, las de cada empresa y la copia
 * cifrada (caja negra). Estas consultas también quedan registradas.
 */
@RestController
@RequestMapping("/api/auditoria")
@PreAuthorize("hasAnyRole('ADMINISTRADOR', 'SUPER_ADMIN')")
public class AuditoriaController {

    /** Cabecera con el pase que entrega {@code POST /api/auditoria/desbloquear}. */
    public static final String CABECERA_PASE = "X-Bitacora-Pase";
    private static final int MAXIMO_CAJA_NEGRA = 300;

    private final AuditoriaService auditoriaService;
    private final PaseBitacora paseBitacora;

    public AuditoriaController(AuditoriaService auditoriaService, PaseBitacora paseBitacora) {
        this.auditoriaService = auditoriaService;
        this.paseBitacora = paseBitacora;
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

    /** El Super Admin escribe la clave de la bitácora y recibe un pase de 30 minutos. */
    @PostMapping("/desbloquear")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PaseResponse desbloquear(@Valid @RequestBody DesbloqueoRequest request, Principal principal) {
        return paseBitacora.emitir(principal.getName(), request.clave());
    }

    @GetMapping("/empresas/{idEmpresa}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PaginaBitacora consultarEmpresa(
            @PathVariable Long idEmpresa,
            @RequestHeader(value = CABECERA_PASE, required = false) String pase,
            Principal principal,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) String operacion,
            @RequestParam(required = false) String ip,
            @RequestParam(required = false) String resultado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        paseBitacora.validar(principal.getName(), pase);
        return auditoriaService.consultar(idEmpresa,
                new FiltroBitacora(usuario, operacion, ip, resultado, desde, hasta), pagina, tamano);
    }

    @GetMapping("/empresas/{idEmpresa}/verificar")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public VerificacionResponse verificarEmpresa(@PathVariable Long idEmpresa,
            @RequestHeader(value = CABECERA_PASE, required = false) String pase, Principal principal) {
        paseBitacora.validar(principal.getName(), pase);
        return auditoriaService.verificar(idEmpresa);
    }

    /** Copia cifrada de la cadena de la plataforma. */
    @GetMapping("/caja-negra")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CajaNegraResponse cajaNegraPlataforma(
            @RequestHeader(value = CABECERA_PASE, required = false) String pase, Principal principal) {
        paseBitacora.validar(principal.getName(), pase);
        return auditoriaService.cajaNegra(null, MAXIMO_CAJA_NEGRA);
    }

    @GetMapping("/empresas/{idEmpresa}/caja-negra")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CajaNegraResponse cajaNegraEmpresa(@PathVariable Long idEmpresa,
            @RequestHeader(value = CABECERA_PASE, required = false) String pase, Principal principal) {
        paseBitacora.validar(principal.getName(), pase);
        return auditoriaService.cajaNegra(idEmpresa, MAXIMO_CAJA_NEGRA);
    }

    @ExceptionHandler(BitacoraBloqueadaException.class)
    ResponseEntity<Map<String, Object>> bitacoraBloqueada(BitacoraBloqueadaException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "timestamp", Instant.now().toString(),
                "status", HttpStatus.FORBIDDEN.value(),
                "error", "Forbidden",
                "code", "BITACORA_BLOQUEADA",
                "message", exception.getMessage()));
    }

    /** Empresa del Admin, o {@code null} (cadena de la plataforma) para el Super Admin. */
    private Long cadenaDelUsuario() {
        return TenantContext.isSuperAdmin() ? null : TenantContext.requireTenantId();
    }
}
