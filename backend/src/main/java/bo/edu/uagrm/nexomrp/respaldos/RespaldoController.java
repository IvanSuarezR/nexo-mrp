package bo.edu.uagrm.nexomrp.respaldos;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.GenerarRequest;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.ModuloResponse;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.ProgramacionRequest;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.ProgramacionResponse;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.RespaldoResponse;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.RestaurarRequest;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.RestauracionResponse;
import jakarta.validation.Valid;

/**
 * Respaldos de la empresa del Admin (HU-53). Requiere el módulo RESPALDOS del plan; los automáticos,
 * además, un plan con respaldos automáticos.
 */
@RestController
public class RespaldoController {

    private final RespaldoService respaldoService;
    private final RespaldoProgramadoService programado;
    private final RespaldoProperties propiedades;

    public RespaldoController(RespaldoService respaldoService, RespaldoProgramadoService programado,
            RespaldoProperties propiedades) {
        this.respaldoService = respaldoService;
        this.programado = programado;
        this.propiedades = propiedades;
    }

    @GetMapping("/api/respaldos/modulos")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<ModuloResponse> modulos() {
        return Arrays.stream(ModuloRespaldo.values())
                .map(m -> new ModuloResponse(m.name(), m.getNombre(), m.getDescripcion())).toList();
    }

    @GetMapping("/api/respaldos")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<RespaldoResponse> listar() {
        return respaldoService.listar(TenantContext.requireTenantId());
    }

    @PostMapping("/api/respaldos")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<RespaldoResponse> generar(@RequestBody(required = false) GenerarRequest request,
            Authentication auth) {
        RespaldoResponse respaldo = respaldoService.generar(TenantContext.requireTenantId(),
                request == null ? List.of() : request.modulos(), RespaldoEmpresa.MANUAL, auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(respaldo);
    }

    @PostMapping("/api/respaldos/{id}/restaurar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public RestauracionResponse restaurar(@PathVariable Long id, @Valid @RequestBody RestaurarRequest request) {
        return respaldoService.restaurar(TenantContext.requireTenantId(), id, request.modo(), request.modulos());
    }

    @GetMapping("/api/respaldos/{id}/descargar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        RespaldoService.ArchivoRespaldo archivo = respaldoService.descargar(TenantContext.requireTenantId(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/gzip"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(archivo.nombre()).build().toString())
                .body(archivo.contenido());
    }

    @DeleteMapping("/api/respaldos/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        respaldoService.eliminar(TenantContext.requireTenantId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/respaldos/programacion")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ProgramacionResponse programacion() {
        return respaldoService.programacion(TenantContext.requireTenantId());
    }

    @PutMapping("/api/respaldos/programacion")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ProgramacionResponse programar(@Valid @RequestBody ProgramacionRequest request, Authentication auth) {
        return respaldoService.programar(TenantContext.requireTenantId(), request, auth.getName());
    }

    /**
     * Disparo externo para Cloud Scheduler: ejecuta los respaldos automáticos pendientes. Solo responde si
     * el token coincide con {@code app.respaldos.token-programador}.
     */
    @PostMapping("/api/plataforma/respaldos/programados")
    public ResponseEntity<Map<String, Integer>> ejecutarProgramados(
            @RequestHeader(name = "X-Programador-Token", required = false) String token) {
        String esperado = propiedades.tokenProgramador();
        if (esperado == null || esperado.isBlank() || token == null
                || !MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(Map.of("generados", programado.ejecutarPendientes()));
    }
}
